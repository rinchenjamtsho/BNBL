package com.pms.system.employee.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.employee.enums.EmployeeDocumentType;
import com.pms.system.pms.entity.EmployeeDocument;

@Repository
public interface EmployeeDocumentRepository extends JpaRepository<EmployeeDocument, Long> {

	List<EmployeeDocument> findByEmployeeIdAndDocumentTypeOrderByUploadedAtDesc(
			Long employeeId, EmployeeDocumentType documentType);
}
