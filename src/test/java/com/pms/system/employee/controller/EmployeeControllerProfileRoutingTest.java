package com.pms.system.employee.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.employee.dto.EmployeeDocumentDTO;
import com.pms.system.employee.enums.EmployeeDocumentType;
import com.pms.system.employee.repository.EmployeeLifecycleHistoryRepository;
import com.pms.system.employee.service.EmployeeDocumentService;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.organization.dto.ReportingHierarchy;
import com.pms.system.organization.dto.ReportingHierarchyNode;
import com.pms.system.organization.service.ReportingHierarchyService;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.dto.EmployeeDTO;
import com.pms.system.pms.entity.EmployeeLifecycleHistory;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

class EmployeeControllerProfileRoutingTest {

	@Test
	void resolvesUnexpandedIdPlaceholderToSignedInEmployeesProfile() {
		EmployeeService employeeService = mock(EmployeeService.class);
		EmployeeDocumentService documentService = mock(EmployeeDocumentService.class);
		EmployeeLifecycleHistoryRepository lifecycleHistoryRepository = mock(EmployeeLifecycleHistoryRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		AuditLogService auditLogService = mock(AuditLogService.class);
		ReportingHierarchyService reportingHierarchyService = mock(ReportingHierarchyService.class);
		EmployeeController controller = new EmployeeController(employeeService, documentService,
				lifecycleHistoryRepository, userRepository, auditLogService, reportingHierarchyService);

		User user = new User();
		user.setUsername("employee01");
		user.setEmailAddress("employee@example.com");
		when(userRepository.findByUsername("employee01")).thenReturn(Optional.of(user));
		EmployeeDTO employee = new EmployeeDTO();
		employee.setId(42L);
		employee.setEmail("employee@example.com");
		employee.setEmployeeCode("EMPLOYEE01");
		employee.setEmployeeName("Example Employee");
		when(employeeService.getAllEmployees()).thenReturn(List.of(employee));
		when(employeeService.getEmployeeById(42L)).thenReturn(employee);
		ReportingHierarchy hierarchy = new ReportingHierarchy(
				List.of(new ReportingHierarchyNode(42L, employee.getEmployeeCode(), employee.getEmployeeName(),
						"Analyst", "Finance", "Head Office", true)),
				"No reporting authority is recorded for this employee.", false);
		when(reportingHierarchyService.getReportingHierarchy(42L)).thenReturn(hierarchy);
		when(documentService.getDocuments(42L, EmployeeDocumentType.RESUME)).thenReturn(List.<EmployeeDocumentDTO>of());
		when(documentService.getDocuments(42L, EmployeeDocumentType.CERTIFICATION))
				.thenReturn(List.<EmployeeDocumentDTO>of());
		EmployeeLifecycleHistory lifecycleEvent = new EmployeeLifecycleHistory();
		lifecycleEvent.setEventType("TRANSFER");
		when(lifecycleHistoryRepository.findByEmployeeIdOrderBySourceChangedAtDescIdDesc(42L))
				.thenReturn(List.of(lifecycleEvent));

		ExtendedModelMap model = new ExtendedModelMap();
		String view = controller.showEmployeeProfile("{id}", "work", model, () -> "employee01",
				new MockHttpServletRequest("GET", "/employees/{id}/profile"));

		assertEquals("employee/employee-profile", view);
		assertEquals(employee, model.getAttribute("employee"));
		assertEquals(hierarchy, model.getAttribute("reportingHierarchy"));
		assertEquals(List.of(lifecycleEvent), model.getAttribute("lifecycleHistory"));
	}

	@Test
	void documentUploadFailureUsesPopupErrorFlashAttribute() {
		EmployeeService employeeService = mock(EmployeeService.class);
		EmployeeDocumentService documentService = mock(EmployeeDocumentService.class);
		EmployeeLifecycleHistoryRepository lifecycleHistoryRepository = mock(EmployeeLifecycleHistoryRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		AuditLogService auditLogService = mock(AuditLogService.class);
		ReportingHierarchyService reportingHierarchyService = mock(ReportingHierarchyService.class);
		EmployeeController controller = new EmployeeController(employeeService, documentService,
				lifecycleHistoryRepository, userRepository, auditLogService, reportingHierarchyService);

		User user = new User();
		user.setUsername("employee01");
		when(userRepository.findByUsername("employee01")).thenReturn(Optional.of(user));
		when(employeeService.getAllEmployees()).thenReturn(List.of(employee(42L, "EMPLOYEE01", "Example Employee")));
		MockMultipartFile file = new MockMultipartFile("file", "resume.pdf", "application/pdf", new byte[] { 1 });
		doThrow(new IllegalArgumentException("Unsupported file."))
				.when(documentService).upload(42L, EmployeeDocumentType.RESUME, file, "employee01");
		RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();

		String redirect = controller.uploadEmployeeDocument(42L, EmployeeDocumentType.RESUME, file,
				() -> "employee01", redirectAttributes);

		assertEquals("redirect:/employees/42/profile?tab=resume", redirect);
		assertEquals(Map.of("errorMessage", "Unsupported file."), redirectAttributes.getFlashAttributes());
	}

	@Test
	void employeeListIsLimitedToSignedInEmployeeAndSupportsFilters() {
		EmployeeService employeeService = mock(EmployeeService.class);
		EmployeeDocumentService documentService = mock(EmployeeDocumentService.class);
		EmployeeLifecycleHistoryRepository lifecycleHistoryRepository = mock(EmployeeLifecycleHistoryRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		AuditLogService auditLogService = mock(AuditLogService.class);
		ReportingHierarchyService reportingHierarchyService = mock(ReportingHierarchyService.class);
		EmployeeController controller = new EmployeeController(employeeService, documentService,
				lifecycleHistoryRepository, userRepository, auditLogService, reportingHierarchyService);
		User user = new User();
		user.setUsername("EMP-1");
		when(userRepository.findByUsername("EMP-1")).thenReturn(Optional.of(user));
		EmployeeDTO own = employee(1L, "EMP-1", "Ani Dorji");
		EmployeeDTO unrelated = employee(2L, "EMP-2", "Karma Wangdi");
		when(employeeService.getAllEmployees()).thenReturn(List.of(own, unrelated));

		ExtendedModelMap model = new ExtendedModelMap();
		controller.showAllEmployees("Ani", null, null, null, null, model, () -> "EMP-1");

		assertEquals(List.of(own), model.getAttribute("employees"));
	}

	@Test
	void supervisorListIncludesOnlySelfAndDirectReports() {
		EmployeeService employeeService = mock(EmployeeService.class);
		EmployeeDocumentService documentService = mock(EmployeeDocumentService.class);
		EmployeeLifecycleHistoryRepository lifecycleHistoryRepository = mock(EmployeeLifecycleHistoryRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		AuditLogService auditLogService = mock(AuditLogService.class);
		ReportingHierarchyService reportingHierarchyService = mock(ReportingHierarchyService.class);
		EmployeeController controller = new EmployeeController(employeeService, documentService,
				lifecycleHistoryRepository, userRepository, auditLogService, reportingHierarchyService);
		User user = new User();
		user.setUsername("SUP-1");
		Role role = new Role();
		role.setRoleName("ROLE_SUPERVISOR");
		user.addRole(role);
		when(userRepository.findByUsername("SUP-1")).thenReturn(Optional.of(user));
		EmployeeDTO supervisor = employee(1L, "SUP-1", "Supervisor");
		EmployeeDTO report = employee(2L, "EMP-2", "Direct Report");
		report.setManagerId(1L);
		EmployeeDTO other = employee(3L, "EMP-3", "Other Employee");
		when(employeeService.getAllEmployees()).thenReturn(List.of(supervisor, report, other));

		ExtendedModelMap model = new ExtendedModelMap();
		controller.showAllEmployees(null, null, null, null, null, model, () -> "SUP-1");

		assertEquals(List.of(supervisor, report), model.getAttribute("employees"));
	}

	@Test
	void employeeCsvExportAppliesScopeAndAuditsFiltersAndRowCount() {
		EmployeeService employeeService = mock(EmployeeService.class);
		EmployeeDocumentService documentService = mock(EmployeeDocumentService.class);
		EmployeeLifecycleHistoryRepository lifecycleHistoryRepository = mock(EmployeeLifecycleHistoryRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		AuditLogService auditLogService = mock(AuditLogService.class);
		ReportingHierarchyService reportingHierarchyService = mock(ReportingHierarchyService.class);
		EmployeeController controller = new EmployeeController(employeeService, documentService,
				lifecycleHistoryRepository, userRepository, auditLogService, reportingHierarchyService);
		User user = new User();
		user.setId(7L);
		user.setUsername("SUP-1");
		Role role = new Role();
		role.setRoleName("ROLE_SUPERVISOR");
		user.addRole(role);
		when(userRepository.findByUsername("SUP-1")).thenReturn(Optional.of(user));
		EmployeeDTO supervisor = employee(1L, "SUP-1", "Supervisor");
		EmployeeDTO directReport = employee(2L, "EMP-2", "Direct Report");
		directReport.setManagerId(1L);
		EmployeeDTO unrelated = employee(3L, "EMP-3", "Other Employee");
		when(employeeService.getAllEmployees()).thenReturn(List.of(supervisor, directReport, unrelated));
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/employees/export");
		request.setRemoteAddr("192.0.2.10");
		request.addHeader("User-Agent", "employee-export-test");

		ResponseEntity<byte[]> response = controller.exportEmployees("Direct", null, null, null, null,
				() -> "SUP-1", request);

		String csv = new String(response.getBody(), java.nio.charset.StandardCharsets.UTF_8);
		assertTrue(csv.contains("\"EMP-2\",\"Direct Report\""));
		assertFalse(csv.contains("Other Employee"));
		ArgumentCaptor<AuditLogDTO> accessLog = ArgumentCaptor.forClass(AuditLogDTO.class);
		verify(auditLogService).createAuditLog(accessLog.capture());
		assertEquals(AuditActionType.EXPORTED, accessLog.getValue().getActionType());
		assertEquals(AuditEntityType.EMPLOYEE, accessLog.getValue().getEntityType());
		assertEquals(7L, accessLog.getValue().getUserId());
		assertEquals("192.0.2.10", accessLog.getValue().getIpAddress());
		assertEquals("employee-export-test", accessLog.getValue().getUserAgent());
		assertTrue(accessLog.getValue().getDetails().contains("q=Direct"));
		assertTrue(accessLog.getValue().getDetails().contains("recordCount=1"));
	}

	@Test
	void profileDoesNotExposeReportsOutsideSignedInUsersScope() {
		EmployeeService employeeService = mock(EmployeeService.class);
		EmployeeDocumentService documentService = mock(EmployeeDocumentService.class);
		EmployeeLifecycleHistoryRepository lifecycleHistoryRepository = mock(EmployeeLifecycleHistoryRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		AuditLogService auditLogService = mock(AuditLogService.class);
		ReportingHierarchyService reportingHierarchyService = mock(ReportingHierarchyService.class);
		EmployeeController controller = new EmployeeController(employeeService, documentService,
				lifecycleHistoryRepository, userRepository, auditLogService, reportingHierarchyService);
		User user = new User();
		user.setUsername("SUP-1");
		Role role = new Role();
		role.setRoleName("ROLE_SUPERVISOR");
		user.addRole(role);
		when(userRepository.findByUsername("SUP-1")).thenReturn(Optional.of(user));
		EmployeeDTO supervisor = employee(1L, "SUP-1", "Supervisor");
		EmployeeDTO report = employee(2L, "EMP-2", "Direct Report");
		report.setManagerId(supervisor.getId());
		when(employeeService.getAllEmployees()).thenReturn(List.of(supervisor, report));
		when(employeeService.getEmployeeById(report.getId())).thenReturn(report);
		ReportingHierarchy hierarchy = new ReportingHierarchy(
				List.of(new ReportingHierarchyNode(report.getId(), report.getEmployeeCode(), report.getEmployeeName(),
						null, null, null, true)),
				"No reporting authority is recorded for this employee.", false);
		when(reportingHierarchyService.getReportingHierarchy(report.getId())).thenReturn(hierarchy);

		ExtendedModelMap model = new ExtendedModelMap();
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/employees/2/profile");
		request.setRemoteAddr("192.0.2.10");
		request.addHeader("User-Agent", "employee-profile-test");
		controller.showEmployeeProfile("2", "work", model, () -> "SUP-1", request);

		assertEquals(hierarchy, model.getAttribute("reportingHierarchy"));
		ArgumentCaptor<AuditLogDTO> accessLog = ArgumentCaptor.forClass(AuditLogDTO.class);
		verify(auditLogService).createAuditLog(accessLog.capture());
		assertEquals(AuditActionType.VIEWED, accessLog.getValue().getActionType());
		assertEquals(AuditEntityType.EMPLOYEE, accessLog.getValue().getEntityType());
		assertEquals(report.getId(), accessLog.getValue().getEntityId());
		assertEquals("192.0.2.10", accessLog.getValue().getIpAddress());
		assertEquals("employee-profile-test", accessLog.getValue().getUserAgent());
	}

	private static EmployeeDTO employee(Long id, String code, String name) {
		EmployeeDTO employee = new EmployeeDTO();
		employee.setId(id);
		employee.setEmployeeCode(code);
		employee.setEmployeeName(name);
		return employee;
	}
}
