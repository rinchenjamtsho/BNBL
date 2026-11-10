package com.pms.system.employee.service;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import com.pms.system.employee.dto.EmployeeDocumentDTO;
import com.pms.system.employee.dto.EmployeeDocumentDownload;
import com.pms.system.employee.enums.EmployeeDocumentType;

public interface EmployeeDocumentService {

	List<EmployeeDocumentDTO> getDocuments(Long employeeId, EmployeeDocumentType documentType);

	EmployeeDocumentDTO upload(Long employeeId, EmployeeDocumentType documentType, MultipartFile file,
			String uploadedBy);

	EmployeeDocumentDownload download(Long documentId);
}
