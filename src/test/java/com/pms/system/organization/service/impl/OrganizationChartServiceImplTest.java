package com.pms.system.organization.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.organization.service.ReportingHierarchyResolver;
import com.pms.system.pms.dto.OrgChartDTO;
import com.pms.system.pms.entity.Employee;

@ExtendWith(MockitoExtension.class)
class OrganizationChartServiceImplTest {

	@Mock
	private EmployeeRepository employeeRepository;

	private OrganizationChartServiceImpl organizationChartService;

	@BeforeEach
	void setUp() {
		organizationChartService = new OrganizationChartServiceImpl(employeeRepository,
				new ReportingHierarchyResolver());
	}

	@Test
	void buildsDepartmentAndPositionHierarchyAcrossEveryOrganizationRoot() {
		Employee financeManager = employee(1L, null, "Finance Manager", "Finance Department", "Tashi Wangchuk");
		Employee financeOfficer = employee(2L, 1L, "Accounts Officer", "Finance Department", "Pema Choden");
		Employee operationsManager = employee(3L, null, "Operations Manager", "Operations Department", "Karma Dorji");
		when(employeeRepository.findAll())
				.thenReturn(List.of(operationsManager, financeOfficer, financeManager));

		OrgChartDTO organization = organizationChartService.getFullOrganizationTree();

		assertEquals("Organization", organization.getEmployeeName());
		assertEquals(2, organization.getChildren().size());
		OrgChartDTO financeRoot = organization.getChildren().get(0);
		assertEquals("Finance Department", financeRoot.getDepartment());
		assertEquals("Finance Manager", financeRoot.getDesignation());
		assertEquals("Accounts Officer", financeRoot.getChildren().get(0).getDesignation());
		assertEquals("Finance Department", financeRoot.getChildren().get(0).getDepartment());
		assertEquals("Operations Department", organization.getChildren().get(1).getDepartment());
	}

	@Test
	void breaksManagerCyclesAndStillIncludesAllEmployees() {
		Employee first = employee(1L, 2L, "Team Lead", "Technology", "Asha Dorji");
		Employee second = employee(2L, 1L, "Systems Officer", "Technology", "Sonam Wangdi");
		when(employeeRepository.findAll()).thenReturn(List.of(first, second));

		OrgChartDTO organization = organizationChartService.getFullOrganizationTree();

		assertEquals(1, organization.getChildren().size());
		assertEquals("Sonam Wangdi", organization.getChildren().get(0).getEmployeeName());
		assertEquals("Asha Dorji", organization.getChildren().get(0).getChildren().get(0).getEmployeeName());
		assertTrue(organization.getChildren().get(0).getChildren().get(0).getChildren().isEmpty());
	}

	private static Employee employee(Long id, Long managerId, String position, String department, String name) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setManagerId(managerId);
		employee.setPositionJobTitle(position);
		employee.setDepartment(department);
		employee.setEmployeeName(name);
		employee.setEmployeeCode("EMP" + id);
		return employee;
	}
}
