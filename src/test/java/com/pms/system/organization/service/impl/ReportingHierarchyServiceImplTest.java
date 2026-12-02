package com.pms.system.organization.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.organization.service.ReportingHierarchyResolver;
import com.pms.system.pms.entity.Employee;

@ExtendWith(MockitoExtension.class)
class ReportingHierarchyServiceImplTest {

	@Mock
	private EmployeeRepository employeeRepository;

	private ReportingHierarchyServiceImpl service;

	@BeforeEach
	void setUp() {
		service = new ReportingHierarchyServiceImpl(employeeRepository, new ReportingHierarchyResolver());
	}

	@Test
	void resolvesAnUnboundedReportingChainFromPositionAndOrganizationCodes() {
		List<Employee> employees = List.of(
				employee(1L, "CEO", "Board", "D1", "B1"),
				employee(2L, "Director", "CEO", "D1", "B1"),
				employee(3L, "Chief", "Director", "D1", "B1"),
				employee(4L, "Manager", "Chief", "D1", "B1"),
				employee(5L, "Employee", "Manager", "D1", "B1"));
		when(employeeRepository.findAll()).thenReturn(employees);

		var hierarchy = service.getReportingHierarchy(5L);

		assertEquals(List.of(1L, 2L, 3L, 4L, 5L),
				hierarchy.getMembers().stream().map(member -> member.getEmployeeId()).toList());
		assertTrue(hierarchy.getMembers().get(4).isCurrentEmployee());
		assertFalse(hierarchy.isCircularReference());
	}

	@Test
	void resolvesTheReportingEmployeeByPositionCodeWhenTitlesDiffer() {
		Employee manager = employee(1L, "Position Owner", null, "D1", "B1");
		manager.setDesignationCode("POS-1");
		Employee employee = employee(2L, "Employee", "Different title", "D1", "B1");
		employee.setReportToPositionCode("POS-1");
		when(employeeRepository.findAll()).thenReturn(List.of(manager, employee));

		var hierarchy = service.getReportingHierarchy(2L);

		assertEquals(List.of(1L, 2L),
				hierarchy.getMembers().stream().map(member -> member.getEmployeeId()).toList());
	}

	@Test
	void resolvesReportingEmployeeByEmployeeCodeWhenDesignationCodeDiffers() {
		Employee manager = employee(1L, "Head, Retail Credit", null, "D1", "B1");
		manager.setEmployeeCode("AUTH-1");
		Employee employee = employee(2L, "Employee", "Unmatched authority title", "D1", "B1");
		employee.setReportToPositionCode("AUTH-1");
		when(employeeRepository.findAll()).thenReturn(List.of(manager, employee));

		var hierarchy = service.getReportingHierarchy(2L);

		assertEquals(List.of(1L, 2L),
				hierarchy.getMembers().stream().map(member -> member.getEmployeeId()).toList());
	}

	@Test
	void matchesEquivalentReportingTitlesAndUsesDepartmentToDisambiguate() {
		Employee retailManager = employee(1L, "Head, Retail Credit", null, "D1", "B1");
		Employee corporateManager = employee(2L, "Head, Corporate Credit", null, "D2", "B1");
		Employee employee = employee(3L, "Employee", "Head Credit", "D1", "B1");
		when(employeeRepository.findAll()).thenReturn(List.of(retailManager, corporateManager, employee));

		var hierarchy = service.getReportingHierarchy(3L);

		assertEquals(List.of(1L, 3L),
				hierarchy.getMembers().stream().map(member -> member.getEmployeeId()).toList());
	}

	@Test
	void matchesReportingTitleWithGenericOfficerSuffix() {
		Employee manager = employee(1L, "Chief, Finance", null, "D1", "B1");
		Employee employee = employee(2L, "Employee", "Chief Finance Officer", "D1", "B1");
		when(employeeRepository.findAll()).thenReturn(List.of(manager, employee));

		var hierarchy = service.getReportingHierarchy(2L);

		assertEquals(List.of(1L, 2L),
				hierarchy.getMembers().stream().map(member -> member.getEmployeeId()).toList());
	}

	@Test
	void reportingPositionFieldsTakePrecedenceOverStaleManagerId() {
		Employee manager = employee(1L, "Manager", null, "D1", "B1");
		manager.setDesignationCode("MGR-CODE");
		Employee staleManager = employee(2L, "Other Manager", null, "D1", "B1");
		Employee employee = employee(3L, "Employee", "Manager", "D1", "B1");
		employee.setReportToPositionCode("MGR-CODE");
		employee.setManagerId(staleManager.getId());
		when(employeeRepository.findAll()).thenReturn(List.of(manager, staleManager, employee));

		var hierarchy = service.getReportingHierarchy(3L);

		assertEquals(List.of(1L, 3L),
				hierarchy.getMembers().stream().map(member -> member.getEmployeeId()).toList());
	}

	@Test
	void stopsAndReportsCircularEmployeeManagerReferences() {
		Employee first = employee(1L, "First", null, "D1", "B1");
		Employee second = employee(2L, "Second", null, "D1", "B1");
		first.setManagerId(2L);
		second.setManagerId(1L);
		when(employeeRepository.findAll()).thenReturn(List.of(first, second));

		var hierarchy = service.getReportingHierarchy(1L);

		assertEquals(2, hierarchy.getMembers().size());
		assertTrue(hierarchy.isCircularReference());
		assertTrue(hierarchy.getMessage().contains("circular"));
	}

	@Test
	void doesNotGuessWhenMultipleEmployeesMatchAReportingPosition() {
		Employee employee = employee(3L, "Employee", "Manager", "D1", "B1");
		when(employeeRepository.findAll()).thenReturn(List.of(
				employee(1L, "Manager", "Director", "D1", "B1"),
				employee(2L, "Manager", "Director", "D1", "B1"),
				employee));

		var hierarchy = service.getReportingHierarchy(3L);

		assertEquals(List.of(3L),
				hierarchy.getMembers().stream().map(member -> member.getEmployeeId()).toList());
		assertTrue(hierarchy.getMessage().contains("Multiple employees"));
	}

	@Test
	void reportsBothEmployeeMasterReportingValuesWhenAuthorityIsMissing() {
		Employee employee = employee(1L, "Employee", "Missing Authority", "D1", "B1");
		employee.setReportToPositionCode("POS-MISSING");
		when(employeeRepository.findAll()).thenReturn(List.of(employee));

		var hierarchy = service.getReportingHierarchy(1L);

		assertTrue(hierarchy.getMessage().contains("POS-MISSING"));
		assertTrue(hierarchy.getMessage().contains("Missing Authority"));
	}

	@Test
	void listsDirectReportsResolvedToTheSelectedEmployee() {
		Employee manager = employee(1L, "Manager", null, "D1", "B1");
		manager.setDesignationCode("MGR");
		Employee byCode = employee(2L, "Analyst", null, "D1", "B1");
		byCode.setReportToPositionCode("MGR");
		Employee byTitle = employee(3L, "Officer", "Manager", "D1", "B1");
		Employee unrelated = employee(4L, "Clerk", "Director", "D1", "B1");
		when(employeeRepository.findAll()).thenReturn(List.of(manager, byCode, byTitle, unrelated));

		var hierarchy = service.getReportingHierarchy(1L);

		assertEquals(List.of(2L, 3L),
				hierarchy.getDirectReports().stream().map(report -> report.getEmployeeId()).toList());
	}

	@Test
	void givesConciseHrGuidanceWhenTheReportingPositionMatchesNoOne() {
		Employee employee = employee(1L, "Employee", "Missing Authority", "D1", "B1");
		employee.setReportToPositionCode("POS-MISSING");
		when(employeeRepository.findAll()).thenReturn(List.of(employee));

		var hierarchy = service.getReportingHierarchy(1L);

		assertEquals("Please ask HR to update it.", hierarchy.getDisplayMessage());
	}

	private static Employee employee(Long id, String position, String reportsToPosition,
			String departmentCode, String branchCode) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setEmployeeCode("EMP" + id);
		employee.setEmployeeName("Employee " + id);
		employee.setPositionJobTitle(position);
		employee.setReportToPosition(reportsToPosition);
		employee.setDepartmentCode(departmentCode);
		employee.setDepartment("Department " + departmentCode);
		employee.setBranchCode(branchCode);
		employee.setBranch("Branch " + branchCode);
		return employee;
	}
}
