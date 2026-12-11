package com.pms.system.goalsheet.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.goal.service.GoalService;
import com.pms.system.goalsheet.GoalSheetApprovalRoutingService;
import com.pms.system.goalsheet.service.GoalSheetExportService;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.master.service.GoalSheetPermissionService;
import com.pms.system.master.service.ExecutiveGoalSheetSetterService;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

class GoalSheetWordExportControllerTest {

	@Test
	void finalizedGoalSheetCanBeDownloadedAsWordByAnAuthorizedUser() throws Exception {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		GoalSheetExportService exportService = mock(GoalSheetExportService.class);
		UserRepository userRepository = mock(UserRepository.class);
		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				exportService,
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

		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(42L);
		sheet.setStatus(ApplicationStatus.COMPLETED);
		sheet.setGoals(List.of());
		when(goalSheetService.getGoalSheetById(42L)).thenReturn(sheet);
		when(goalService.getByGoalSheetId(42L)).thenReturn(List.of(new GoalDTO()));

		User admin = new User();
		Role role = new Role();
		role.setRoleName("ADMIN");
		admin.addRole(role);
		when(userRepository.findByUsername("ADMIN001")).thenReturn(java.util.Optional.of(admin));
		byte[] document = { 1, 2, 3 };
		when(exportService.createWord(any(GoalSheetDTO.class), eq(true))).thenReturn(document);
		MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

		mockMvc.perform(get("/goal-sheets/42/export/word").principal(() -> "ADMIN001"))
				.andExpect(status().isOk())
				.andExpect(content().contentType(
						"application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
				.andExpect(content().bytes(document))
				.andExpect(header().string("Content-Disposition",
						org.hamcrest.Matchers.containsString("goal-sheet-42.docx")));

		verify(exportService).createWord(eq(sheet), eq(true));
	}
}
