package com.pms.system.goal.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.goal.service.GoalService;
import com.pms.system.goal.service.TaskService;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.repository.BscPerspectiveRepository;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.OkrRepository;
import com.pms.system.pms.repository.StrategicObjectiveRepository;
import com.pms.system.user.entity.User;
import com.pms.system.user.entity.Role;
import com.pms.system.user.repository.UserRepository;

class GoalControllerEmployeeResolutionTest {

	@Test
	void goalDeactivationRequiresAnAuthorizedGoalSheetEditor() {
		UserRepository userRepository = mock(UserRepository.class);
		GoalService goalService = mock(GoalService.class);
		GoalController controller = controller(mock(EmployeeRepository.class), userRepository,
				mock(GoalSheetRepository.class), mock(GoalRepository.class), goalService);
		User admin = new User();
		Role adminRole = new Role();
		adminRole.setRoleName("ADMIN");
		admin.addRole(adminRole);
		when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
		GoalDTO goal = new GoalDTO();
		goal.setGoalSheetId(5L);
		when(goalService.getGoalById(2L)).thenReturn(goal);

		controller.deactivateGoal(2L, () -> "admin");

		verify(goalService).deactivateGoal(2L);
	}

	@Test
	void resolvesEmployeeCodeBeforeAmbiguousEmailWhenListingGoals() {
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		GoalSheetRepository goalSheetRepository = mock(GoalSheetRepository.class);
		GoalController controller = controller(employeeRepository, userRepository, goalSheetRepository);

		User user = new User();
		user.setEmailAddress("shared@example.com");
		when(userRepository.findByUsername("EMP001")).thenReturn(Optional.of(user));

		Employee employee = new Employee();
		employee.setId(17L);
		employee.setEmployeeCode("EMP001");
		when(employeeRepository.findByEmployeeCodeIgnoreCase("EMP001")).thenReturn(Optional.of(employee));
		when(employeeRepository.findAllByEmailIgnoreCase("shared@example.com"))
				.thenReturn(List.of(new Employee(), new Employee()));
		when(employeeRepository.findByManagerId(17L)).thenReturn(List.of());
		when(goalSheetRepository.findByEmployeeIdOrderByCreatedAtDesc(17L)).thenReturn(List.of());
		when(goalSheetRepository.findBySupervisorIdOrderByCreatedAtDesc(17L)).thenReturn(List.of());

		String view = controller.showAllGoals(new ExtendedModelMap(), () -> "EMP001");

		assertEquals("goal/goal-list", view);
		verify(employeeRepository).findByEmployeeCodeIgnoreCase("EMP001");
		verify(employeeRepository).findAllByEmailIgnoreCase("shared@example.com");
	}

	@Test
	void rejectsAmbiguousEmailWhenLoginIsNotAnEmployeeCode() {
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		GoalController controller = controller(employeeRepository, userRepository, mock(GoalSheetRepository.class));

		User user = new User();
		user.setEmailAddress("shared@example.com");
		when(userRepository.findByUsername("ceo")).thenReturn(Optional.of(user));
		when(employeeRepository.findByEmployeeCodeIgnoreCase("ceo")).thenReturn(Optional.empty());
		when(employeeRepository.findAllByEmailIgnoreCase("shared@example.com")).thenReturn(List.of(
				new Employee(), new Employee()));

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> controller.showAllGoals(new ExtendedModelMap(), () -> "ceo"));

		assertEquals(403, exception.getStatusCode().value());
	}

	@Test
	void appraiserGoalListContainsOnlyAssignedGoalsAndMarksThemForRating() {
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		GoalSheetRepository goalSheetRepository = mock(GoalSheetRepository.class);
		GoalRepository goalRepository = mock(GoalRepository.class);
		GoalService goalService = mock(GoalService.class);
		GoalController controller = controller(employeeRepository, userRepository, goalSheetRepository,
				goalRepository, goalService);

		User user = new User();
		user.setEmailAddress("appraiser@example.com");
		when(userRepository.findByUsername("APPRAISER01")).thenReturn(Optional.of(user));
		Employee appraiser = new Employee();
		appraiser.setId(30L);
		when(employeeRepository.findAllByEmailIgnoreCase("appraiser@example.com"))
				.thenReturn(List.of(appraiser));
		when(employeeRepository.findByManagerId(30L)).thenReturn(List.of());
		when(goalSheetRepository.findByEmployeeIdOrderByCreatedAtDesc(30L)).thenReturn(List.of());
		when(goalSheetRepository.findBySupervisorIdOrderByCreatedAtDesc(30L)).thenReturn(List.of());

		Goal assignedEntity = new Goal();
		assignedEntity.setId(2L);
		assignedEntity.setGoalSheetId(5L);
		assignedEntity.setAssignedEmployeeId(30L);
		when(goalRepository.findByAssignedEmployeeId(30L)).thenReturn(List.of(assignedEntity));
		GoalDTO assignedGoal = new GoalDTO();
		assignedGoal.setId(2L);
		assignedGoal.setGoalSheetId(5L);
		assignedGoal.setAssignedEmployeeId(30L);
		GoalDTO unassignedGoal = new GoalDTO();
		unassignedGoal.setId(3L);
		unassignedGoal.setGoalSheetId(5L);
		unassignedGoal.setAssignedEmployeeId(31L);
		when(goalService.getByGoalSheetId(5L)).thenReturn(List.of(assignedGoal, unassignedGoal));

		ExtendedModelMap model = new ExtendedModelMap();
		assertEquals("goal/goal-list", controller.showAllGoals(model, () -> "APPRAISER01"));
		assertEquals(List.of(assignedGoal), model.getAttribute("goals"));
		assertEquals(java.util.Set.of(2L), model.getAttribute("assignedAppraiserGoalIds"));
	}

	private GoalController controller(EmployeeRepository employeeRepository, UserRepository userRepository,
			GoalSheetRepository goalSheetRepository) {
		return controller(employeeRepository, userRepository, goalSheetRepository,
				mock(GoalRepository.class), mock(GoalService.class));
	}

	private GoalController controller(EmployeeRepository employeeRepository, UserRepository userRepository,
			GoalSheetRepository goalSheetRepository, GoalRepository goalRepository, GoalService goalService) {
		return new GoalController(
				goalService,
				mock(TaskService.class),
				mock(GoalSheetService.class),
				employeeRepository,
				userRepository,
				goalSheetRepository,
				goalRepository,
				mock(StrategicObjectiveRepository.class),
				mock(OkrRepository.class),
				mock(BscPerspectiveRepository.class));
	}
}
