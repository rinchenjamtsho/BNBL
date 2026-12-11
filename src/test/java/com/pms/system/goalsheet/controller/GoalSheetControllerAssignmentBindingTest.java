package com.pms.system.goalsheet.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.util.Optional;
import java.util.List;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.ui.ExtendedModelMap;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.goal.service.GoalService;
import com.pms.system.goalsheet.GoalSheetApprovalRoutingService;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.goalsheet.service.GoalSheetExportService;
import com.pms.system.master.service.GoalSheetPermissionService;
import com.pms.system.master.service.ExecutiveGoalSheetSetterService;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.enums.GoalReviewStatus;
import com.pms.system.enums.PerformanceCycleStatus;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GoalSheetControllerAssignmentBindingTest {

	@Test
	void midYearReviewAllowsGoalSetterToEditAcceptedObjectives() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		UserRepository userRepository = mock(UserRepository.class);
		PerformanceCycleRepository performanceCycleRepository = mock(PerformanceCycleRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		User admin = new User();
		Role adminRole = new Role();
		adminRole.setRoleName("ADMIN");
		admin.addRole(adminRole);
		when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));

		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setStatus(com.pms.system.enums.ApplicationStatus.ACCEPTED);
		sheet.setPerformanceCycleId(42L);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setStatus(PerformanceCycleStatus.IN_PROGRESS);
		cycle.setPerformanceYear(2026);
		cycle.setActive(true);
		cycle.setMidYearStartDate(LocalDate.now().minusDays(1));
		cycle.setMidYearEndDate(LocalDate.now().plusDays(1));
		when(performanceCycleRepository.findById(42L)).thenReturn(Optional.of(cycle));
		GoalDTO acceptedGoal = new GoalDTO();
		acceptedGoal.setId(2L);
		acceptedGoal.setGoalSheetId(1L);
		acceptedGoal.setEmployeeReviewStatus(GoalReviewStatus.ACCEPTED);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of(acceptedGoal));
		when(goalService.getActiveBscPerspectives()).thenReturn(List.of());
		when(goalService.getNextGoalCode()).thenReturn("GOAL-2026001");
		when(employeeService.getAllEmployees()).thenReturn(List.of());

		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				goalService,
				mock(GoalSheetPermissionService.class),
				performanceCycleRepository,
				mock(RatingScaleRepository.class),
				employeeService,
				mock(EmployeeRepository.class),
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));
		ExtendedModelMap model = new ExtendedModelMap();

		controller.viewGoalSheet(1L, model, () -> "admin");

		assertTrue((Boolean) model.getAttribute("canEditGoals"));
		assertEquals(java.util.Set.of(2L), model.getAttribute("canEditGoalIds"));
	}

	@Test
	void deletesGoalThroughTheGoalSheetService() throws Exception {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		UserRepository userRepository = mock(UserRepository.class);
		User admin = new User();
		Role adminRole = new Role();
		adminRole.setRoleName("ADMIN");
		admin.addRole(adminRole);
		when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);

		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				goalService,
				mock(GoalSheetPermissionService.class),
				mock(PerformanceCycleRepository.class),
				mock(RatingScaleRepository.class),
				mock(EmployeeService.class),
				mock(EmployeeRepository.class),
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));
		MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

		mockMvc.perform(post("/goal-sheets/view/1/goals/2/delete")
				.principal(() -> "admin"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/goal-sheets/view/1"));

		verify(goalService).deleteGoalSheetGoal(1L, 2L);
	}

	@Test
	void bindsAssignedKpiOwnerWhenSavingCorporateScorecardObjective() throws Exception {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		UserRepository userRepository = mock(UserRepository.class);
		User admin = new User();
		Role adminRole = new Role();
		adminRole.setRoleName("ADMIN");
		admin.addRole(adminRole);
		when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		when(goalService.saveGoalSheetGoal(eq(1L), any(GoalDTO.class))).thenReturn(new GoalDTO());

		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				goalService,
				mock(GoalSheetPermissionService.class),
				mock(PerformanceCycleRepository.class),
				mock(RatingScaleRepository.class),
				mock(EmployeeService.class),
				mock(EmployeeRepository.class),
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));
		MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

		mockMvc.perform(post("/goal-sheets/view/1/goals/add")
				.principal(() -> "admin")
				.param("goalTitle", "Portfolio growth")
				.param("measures", "FY delivery")
				.param("target", "Grow 8%")
				.param("assignedEmployeeId", "99"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/goal-sheets/edit/1?tab=goals"));

		ArgumentCaptor<GoalDTO> savedGoal = ArgumentCaptor.forClass(GoalDTO.class);
		verify(goalService).saveGoalSheetGoal(eq(1L), savedGoal.capture());
		assertEquals(99L, savedGoal.getValue().getAssignedEmployeeId());
	}
}
