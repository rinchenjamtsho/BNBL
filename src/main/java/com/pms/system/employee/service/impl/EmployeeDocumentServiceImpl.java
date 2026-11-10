package com.pms.system.employee.service.impl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.pms.system.employee.dto.EmployeeDocumentDTO;
import com.pms.system.employee.dto.EmployeeDocumentDownload;
import com.pms.system.employee.enums.EmployeeDocumentType;
import com.pms.system.employee.repository.EmployeeDocumentRepository;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.employee.service.EmployeeDocumentService;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.EmployeeDocument;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class EmployeeDocumentServiceImpl implements EmployeeDocumentService {

	private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;
	private static final Map<String, String> ALLOWED_CONTENT_TYPES = Map.of(
			"pdf", "application/pdf",
			"doc", "application/msword",
			"docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
			"jpg", "image/jpeg",
			"jpeg", "image/jpeg",
			"png", "image/png");

	private final EmployeeDocumentRepository employeeDocumentRepository;
	private final EmployeeRepository employeeRepository;

	@Value("${file.upload-dir:./uploads}")
	private String uploadDirectory;

	@Override
	@Transactional(readOnly = true)
	public List<EmployeeDocumentDTO> getDocuments(Long employeeId, EmployeeDocumentType documentType) {
		return employeeDocumentRepository
				.findByEmployeeIdAndDocumentTypeOrderByUploadedAtDesc(employeeId, documentType)
				.stream()
				.map(this::toDto)
				.toList();
	}

	@Override
	public EmployeeDocumentDTO upload(Long employeeId, EmployeeDocumentType documentType, MultipartFile file,
			String uploadedBy) {
		if (documentType == null) {
			throw new IllegalArgumentException("Choose whether the upload is a resume or certification.");
		}
		if (file == null || file.isEmpty()) {
			throw new IllegalArgumentException("Choose a file to upload.");
		}
		if (file.getSize() > MAX_FILE_SIZE) {
			throw new IllegalArgumentException("The file must be 10 MB or smaller.");
		}

		String originalFilename = StringUtils.cleanPath(
				file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
		originalFilename = StringUtils.getFilename(originalFilename);
		if (originalFilename == null || originalFilename.isBlank() || originalFilename.contains("..")) {
			throw new IllegalArgumentException("Choose a valid file name.");
		}
		if (originalFilename.length() > 255) {
			throw new IllegalArgumentException("The file name must be 255 characters or fewer.");
		}
		String extension = StringUtils.getFilenameExtension(originalFilename);
		String normalizedExtension = extension == null ? "" : extension.toLowerCase(Locale.ROOT);
		if (!ALLOWED_CONTENT_TYPES.containsKey(normalizedExtension)
				|| (documentType == EmployeeDocumentType.RESUME
						&& !List.of("pdf", "doc", "docx").contains(normalizedExtension))) {
			throw new IllegalArgumentException(documentType == EmployeeDocumentType.RESUME
					? "Resume files must be PDF, DOC, or DOCX."
					: "Certification files must be PDF, DOC, DOCX, JPG, JPEG, or PNG.");
		}

		Employee employee = employeeRepository.findById(employeeId)
				.orElseThrow(() -> new IllegalArgumentException("Employee not found."));
		String storedFilename = UUID.randomUUID() + "." + normalizedExtension;
		Path target = resolveDocumentPath(storedFilename);
		try {
			Files.createDirectories(target.getParent());
			file.transferTo(target);
		} catch (IOException e) {
			throw new IllegalStateException("Unable to store the uploaded document.", e);
		}

		EmployeeDocument document = new EmployeeDocument();
		document.setEmployee(employee);
		document.setDocumentType(documentType);
		document.setOriginalFilename(originalFilename);
		document.setStoredFilename(storedFilename);
		document.setContentType(ALLOWED_CONTENT_TYPES.get(normalizedExtension));
		document.setUploadedBy(uploadedBy);
		try {
			return toDto(employeeDocumentRepository.save(document));
		} catch (RuntimeException e) {
			try {
				Files.deleteIfExists(target);
			} catch (IOException cleanupException) {
				log.error("Unable to remove an unregistered employee document after save failure.", cleanupException);
			}
			throw e;
		}
	}

	@Override
	@Transactional(readOnly = true)
	public EmployeeDocumentDownload download(Long documentId) {
		EmployeeDocument document = employeeDocumentRepository.findById(documentId)
				.orElseThrow(() -> new IllegalArgumentException("Employee document was not found."));
		Path path = resolveDocumentPath(document.getStoredFilename());
		if (!Files.isRegularFile(path)) {
			throw new IllegalArgumentException("Employee document file was not found.");
		}
		try {
			Resource resource = new UrlResource(path.toUri());
			if (!resource.exists() || !resource.isReadable()) {
				throw new IllegalArgumentException("Employee document cannot be read.");
			}
			return new EmployeeDocumentDownload(toDto(document), resource, document.getContentType());
		} catch (IOException e) {
			throw new IllegalStateException("Unable to read the employee document.", e);
		}
	}

	private Path resolveDocumentPath(String storedFilename) {
		Path directory = Paths.get(uploadDirectory, "employee-documents").toAbsolutePath().normalize();
		Path document = directory.resolve(storedFilename).normalize();
		if (!document.startsWith(directory)) {
			throw new IllegalArgumentException("Invalid employee document path.");
		}
		return document;
	}

	private EmployeeDocumentDTO toDto(EmployeeDocument document) {
		return new EmployeeDocumentDTO(document.getId(), document.getEmployee().getId(),
				document.getDocumentType(), document.getOriginalFilename(), document.getUploadedAt());
	}
}
