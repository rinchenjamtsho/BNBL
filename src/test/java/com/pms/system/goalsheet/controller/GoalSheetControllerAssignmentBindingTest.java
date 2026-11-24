package com.pms.system.goalsheet.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.goal.service.GoalService;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.goalsheet.service.GoalSheetExportService;
import com.pms.system.master.service.DesignationGroupingService;
import com.pms.system.master.service.EmployeeGroupService;
import com.pms.system.master.service.GoalSheetPermissionService;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.GoalSheetDTO;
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
				mock(DesignationGroupingService.class),
				mock(EmployeeGroupService.class),
				mock(EmployeeService.class),
				mock(EmployeeRepository.class),
				mock(GoalRepository.class),
				userRepository);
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
