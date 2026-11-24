package com.pms.system.employee.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.http.ResponseEntity;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.employee.dto.EmployeeDocumentDTO;
import com.pms.system.employee.enums.EmployeeDocumentType;
import com.pms.system.employee.repository.EmployeeLifecycleHistoryRepository;
import com.pms.system.employee.service.EmployeeDocumentService;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.organization.service.OrganizationHierarchyService;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.dto.EmployeeDTO;
import com.pms.system.pms.dto.OrgChartDTO;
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
		OrganizationHierarchyService organizationHierarchyService = mock(OrganizationHierarchyService.class);
		EmployeeController controller = new EmployeeController(employeeService, documentService,
				lifecycleHistoryRepository, userRepository, auditLogService, organizationHierarchyService);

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
		OrgChartDTO organizationTree = OrgChartDTO.builder()
				.employeeId(42L)
				.employeeName(employee.getEmployeeName())
				.children(List.of())
				.build();
		when(organizationHierarchyService.getOrganizationTree(42L)).thenReturn(organizationTree);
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
		assertEquals(organizationTree, model.getAttribute("orgChart"));
		assertEquals(List.of(lifecycleEvent), model.getAttribute("lifecycleHistory"));
	}

	@Test
	void employeeListIsLimitedToSignedInEmployeeAndSupportsFilters() {
		EmployeeService employeeService = mock(EmployeeService.class);
		EmployeeDocumentService documentService = mock(EmployeeDocumentService.class);
		EmployeeLifecycleHistoryRepository lifecycleHistoryRepository = mock(EmployeeLifecycleHistoryRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		AuditLogService auditLogService = mock(AuditLogService.class);
		OrganizationHierarchyService organizationHierarchyService = mock(OrganizationHierarchyService.class);
		EmployeeController controller = new EmployeeController(employeeService, documentService,
				lifecycleHistoryRepository, userRepository, auditLogService, organizationHierarchyService);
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
		OrganizationHierarchyService organizationHierarchyService = mock(OrganizationHierarchyService.class);
		EmployeeController controller = new EmployeeController(employeeService, documentService,
				lifecycleHistoryRepository, userRepository, auditLogService, organizationHierarchyService);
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
		OrganizationHierarchyService organizationHierarchyService = mock(OrganizationHierarchyService.class);
		EmployeeController controller = new EmployeeController(employeeService, documentService,
				lifecycleHistoryRepository, userRepository, auditLogService, organizationHierarchyService);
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
		OrganizationHierarchyService organizationHierarchyService = mock(OrganizationHierarchyService.class);
		EmployeeController controller = new EmployeeController(employeeService, documentService,
				lifecycleHistoryRepository, userRepository, auditLogService, organizationHierarchyService);
		User user = new User();
		user.setUsername("SUP-1");
		Role role = new Role();
		role.setRoleName("ROLE_SUPERVISOR");
		user.addRole(role);
		when(userRepository.findByUsername("SUP-1")).thenReturn(Optional.of(user));
		EmployeeDTO supervisor = employee(1L, "SUP-1", "Supervisor");
		EmployeeDTO report = employee(2L, "EMP-2", "Direct Report");
		report.setManagerId(supervisor.getId());
		EmployeeDTO nestedReport = employee(3L, "EMP-3", "Nested Report");
		nestedReport.setManagerId(report.getId());
		when(employeeService.getAllEmployees()).thenReturn(List.of(supervisor, report, nestedReport));
		when(employeeService.getEmployeeById(report.getId())).thenReturn(report);
		OrgChartDTO organizationTree = OrgChartDTO.builder()
				.employeeId(report.getId())
				.employeeName(report.getEmployeeName())
				.children(List.of())
				.build();
		when(organizationHierarchyService.getOrganizationTree(report.getId())).thenReturn(organizationTree);

		ExtendedModelMap model = new ExtendedModelMap();
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/employees/2/profile");
		request.setRemoteAddr("192.0.2.10");
		request.addHeader("User-Agent", "employee-profile-test");
		controller.showEmployeeProfile("2", "work", model, () -> "SUP-1", request);

		assertEquals(List.of(), model.getAttribute("directReports"));
		assertEquals(organizationTree, model.getAttribute("orgChart"));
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
