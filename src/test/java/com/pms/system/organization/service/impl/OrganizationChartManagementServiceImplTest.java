package com.pms.system.organization.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.organization.entity.OrganizationAssignment;
import com.pms.system.organization.entity.OrganizationRole;
import com.pms.system.organization.repository.OrganizationAssignmentRepository;
import com.pms.system.pms.entity.Employee;

@ExtendWith(MockitoExtension.class)
class OrganizationChartManagementServiceImplTest {

	@Mock
	private EmployeeRepository employeeRepository;

	@Mock
	private OrganizationAssignmentRepository assignmentRepository;

	@InjectMocks
	private OrganizationChartManagementServiceImpl service;

	@Test
	void buildsDesignedHierarchyFromSeparateAssignments() {
		List<Employee> employees = List.of(
				employee(1L, "CEO"),
				employee(2L, "Director"),
				employee(3L, "Division Chief"),
				employee(4L, "Manager"),
				employee(5L, "Employee"));
		List<OrganizationAssignment> assignments = List.of(
				assignment(1L, null, OrganizationRole.CEO),
				assignment(2L, 1L, OrganizationRole.DIRECTOR),
				assignment(3L, 2L, OrganizationRole.DIVISION_CHIEF),
				assignment(4L, 3L, OrganizationRole.MANAGER),
				assignment(5L, 4L, OrganizationRole.EMPLOYEE));
		when(assignmentRepository.findAllByOrderByEmployeeIdAsc()).thenReturn(assignments);
		when(employeeRepository.findAll()).thenReturn(employees);

		var roots = service.getDesignedOrganizationTree();

		assertEquals("CEO", roots.get(0).getOrganizationalLevel());
		assertEquals("Director", roots.get(0).getChildren().get(0).getOrganizationalLevel());
		assertEquals("Division Chief",
				roots.get(0).getChildren().get(0).getChildren().get(0).getOrganizationalLevel());
		assertEquals("Manager",
				roots.get(0).getChildren().get(0).getChildren().get(0).getChildren().get(0)
						.getOrganizationalLevel());
		assertEquals("Employee",
				roots.get(0).getChildren().get(0).getChildren().get(0).getChildren().get(0)
						.getChildren().get(0).getOrganizationalLevel());
	}

	@Test
	void rejectsAChiefAssignedDirectlyUnderTheCeo() {
		when(employeeRepository.findById(2L)).thenReturn(Optional.of(employee(2L, "Chief")));
		OrganizationAssignment ceo = assignment(1L, null, OrganizationRole.CEO);
		when(assignmentRepository.findByEmployeeId(1L)).thenReturn(Optional.of(ceo));

		assertThrows(IllegalArgumentException.class,
				() -> service.saveAssignment(2L, OrganizationRole.DIVISION_CHIEF, 1L));

		verify(assignmentRepository, org.mockito.Mockito.never()).save(org.mockito.ArgumentMatchers.any());
	}

	@Test
	void savesCustomAssignmentWithoutChangingEmployeeReportingManager() {
		Employee employee = employee(2L, "Director");
		employee.setManagerId(99L);
		OrganizationAssignment ceo = assignment(1L, null, OrganizationRole.CEO);
		when(employeeRepository.findById(2L)).thenReturn(Optional.of(employee));
		when(assignmentRepository.findByEmployeeId(1L)).thenReturn(Optional.of(ceo));
		when(assignmentRepository.findByReportsToEmployeeId(2L)).thenReturn(List.of());

		service.saveAssignment(2L, OrganizationRole.DIRECTOR, 1L);

		verify(assignmentRepository).save(org.mockito.ArgumentMatchers.argThat(assignment ->
				assignment.getEmployeeId().equals(2L)
						&& assignment.getReportsToEmployeeId().equals(1L)
						&& assignment.getRole() == OrganizationRole.DIRECTOR));
		assertEquals(99L, employee.getManagerId());
	}

	private static OrganizationAssignment assignment(Long employeeId, Long parentId, OrganizationRole role) {
		OrganizationAssignment assignment = new OrganizationAssignment();
		assignment.setEmployeeId(employeeId);
		assignment.setReportsToEmployeeId(parentId);
		assignment.setRole(role);
		return assignment;
	}

	private static Employee employee(Long id, String name) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setEmployeeName(name);
		employee.setEmployeeCode("EMP" + id);
		return employee;
	}
}
