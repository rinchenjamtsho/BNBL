package com.pms.system.dashboard.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.entity.Designation;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

	@Mock
	private EmployeeRepository employeeRepository;
	@Mock
	private GoalSheetRepository goalSheetRepository;
	@Mock
	private GoalRepository goalRepository;
	@Mock
	private PerformanceCycleRepository performanceCycleRepository;
	@Mock
	private RatingScaleRepository ratingScaleRepository;
	@Mock
	private UserRepository userRepository;

	@InjectMocks
	private DashboardService dashboardService;

	@Test
	void adminRoleWithRolePrefixGetsOrganizationScope() {
		User user = userWithRole("ROLE_ADMIN");
		Employee firstEmployee = employee(1L, "Employee One", null);
		Employee secondEmployee = employee(2L, "Employee Two", null);
		prepareEmptyDashboard(user, List.of(firstEmployee, secondEmployee));

		DashboardService.DashboardData dashboard = dashboardService.getDashboard("admin", null);

		assertEquals("organization", dashboard.scope());
		assertEquals(2, dashboard.summary().employeeCount());
	}

	@Test
	void departmentHeadWithoutDepartmentStillGetsDepartmentScope() {
		User user = userWithRole("USER");
		Employee departmentHead = employee(7L, "Department Head",
				Designation.builder().designationName("Department Head").build());
		when(userRepository.findByUsername("viewer")).thenReturn(Optional.of(user));
		when(employeeRepository.findByEmailIgnoreCase("viewer@example.com"))
				.thenReturn(Optional.of(departmentHead));
		when(employeeRepository.findAllById(any())).thenReturn(List.of(departmentHead));
		prepareEmptyLists();

		DashboardService.DashboardData dashboard = dashboardService.getDashboard("viewer", null);

		assertEquals("department", dashboard.scope());
		assertEquals(1, dashboard.summary().employeeCount());
	}

	@Test
	void individualScopeLoadsOnlyTheViewersEmployeeId() {
		User user = userWithRole("USER");
		Employee employee = employee(9L, "Individual", null);
		when(userRepository.findByUsername("viewer")).thenReturn(Optional.of(user));
		when(employeeRepository.findByEmailIgnoreCase("viewer@example.com"))
				.thenReturn(Optional.of(employee));
		when(employeeRepository.findAllById(any())).thenReturn(List.of(employee));
		prepareEmptyLists();

		DashboardService.DashboardData dashboard = dashboardService.getDashboard("viewer", null);

		assertEquals("individual", dashboard.scope());
		verify(employeeRepository).findAllById(Set.of(9L));
	}

	private void prepareEmptyDashboard(User user, List<Employee> employees) {
		when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user));
		when(employeeRepository.findByEmailIgnoreCase("viewer@example.com")).thenReturn(Optional.empty());
		when(employeeRepository.findAll()).thenReturn(employees);
		prepareEmptyLists();
	}

	private void prepareEmptyLists() {
		when(goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc()).thenReturn(List.of());
		when(performanceCycleRepository.findAll()).thenReturn(List.of());
		when(performanceCycleRepository.findByActiveTrueOrderByPerformanceYearDescStartDateDesc())
				.thenReturn(List.of());
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc()).thenReturn(List.of());
	}

	private static User userWithRole(String roleName) {
		User user = new User();
		user.setEmailAddress("viewer@example.com");
		user.setFirstname("Viewer");
		Role role = new Role();
		role.setRoleName(roleName);
		user.addRole(role);
		return user;
	}

	private static Employee employee(Long id, String name, Designation designation) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setEmployeeName(name);
		employee.setDesignation(designation);
		return employee;
	}
}
