package com.pms.system.employee.service.impl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import com.pms.system.employee.enums.EmployeeDocumentType;
import com.pms.system.employee.repository.EmployeeDocumentRepository;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.EmployeeDocument;

class EmployeeDocumentServiceImplTest {

	@TempDir
	Path temporaryDirectory;

	@Test
	void uploadsResumeToPrivateStorageAndReturnsDownloadMetadata() throws Exception {
		EmployeeDocumentRepository documentRepository = mock(EmployeeDocumentRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		Employee employee = new Employee();
		employee.setId(8L);
		when(employeeRepository.findById(8L)).thenReturn(Optional.of(employee));
		when(documentRepository.save(any(EmployeeDocument.class))).thenAnswer(invocation -> {
			EmployeeDocument document = invocation.getArgument(0);
			document.setId(31L);
			return document;
		});
		EmployeeDocumentServiceImpl service = new EmployeeDocumentServiceImpl(documentRepository, employeeRepository);
		ReflectionTestUtils.setField(service, "uploadDirectory", temporaryDirectory.toString());
		byte[] contents = "%PDF-1.7 profile".getBytes(StandardCharsets.UTF_8);
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf", "application/pdf", contents);

		var result = service.upload(8L, EmployeeDocumentType.RESUME, file, "employee.user");

		assertEquals(31L, result.getId());
		assertEquals(8L, result.getEmployeeId());
		assertEquals(EmployeeDocumentType.RESUME, result.getDocumentType());
		assertEquals("resume.pdf", result.getOriginalFilename());
		try (Stream<Path> files = Files.list(temporaryDirectory.resolve("employee-documents"))) {
			Path storedFile = files.findFirst().orElseThrow();
			assertArrayEquals(contents, Files.readAllBytes(storedFile));
		}
	}

	@Test
	void rejectsUnsupportedDocumentExtensionsBeforeSaving() {
		EmployeeDocumentRepository documentRepository = mock(EmployeeDocumentRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		EmployeeDocumentServiceImpl service = new EmployeeDocumentServiceImpl(documentRepository, employeeRepository);
		ReflectionTestUtils.setField(service, "uploadDirectory", temporaryDirectory.toString());
		MockMultipartFile file = new MockMultipartFile("file", "script.exe", "application/octet-stream", new byte[] { 1 });

		assertThrows(IllegalArgumentException.class,
				() -> service.upload(8L, EmployeeDocumentType.CERTIFICATION, file, "employee.user"));

		verify(employeeRepository, never()).findById(8L);
		verify(documentRepository, never()).save(any(EmployeeDocument.class));
	}
}
