package com.pms.system.goalsheet.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.enums.GoalReviewStatus;
import com.pms.system.goal.service.GoalService;
import com.pms.system.goalsheet.GoalSheetFinancialYear;
import com.pms.system.goalsheet.service.GoalSheetExportService;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.master.service.DesignationGroupingService;
import com.pms.system.master.service.EmployeeGroupService;
import com.pms.system.master.service.GoalSheetPermissionService;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

class GoalSheetControllerEmployeeResolutionTest {

	@Test
	void resolvesGoalSheetCreatorDetailsFromCapturedEmployeeCode() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				goalService,
				mock(GoalSheetPermissionService.class),
				mock(PerformanceCycleRepository.class),
				mock(RatingScaleRepository.class),
				mock(DesignationGroupingService.class),
				mock(EmployeeGroupService.class),
				employeeService,
				employeeRepository,
				mock(GoalRepository.class),
				userRepository);

		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(20L);
		sheet.setSupervisorId(10L);
		sheet.setCreatedBy("SETTER001");
		sheet.setTemplateCode("STANDARD");
		sheet.setStatus(ApplicationStatus.DRAFT);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of());
		when(goalService.getNextGoalCode()).thenReturn("GOAL-2026001");
		when(employeeService.getAllEmployees()).thenReturn(List.of());

		User user = new User();
		user.setEmailAddress("setter@example.com");
		when(userRepository.findByUsername("SETTER001")).thenReturn(Optional.of(user));
		Employee creator = new Employee();
		creator.setId(10L);
		creator.setEmployeeCode("SETTER001");
		creator.setEmployeeName("Goal Sheet Creator");
		creator.setPositionJobTitle("Manager");
		creator.setDepartment("Operations");
		Employee subject = new Employee();
		subject.setId(20L);
		subject.setPositionJobTitle("Support Staff");
		when(employeeRepository.findByEmployeeCodeIgnoreCase("SETTER001")).thenReturn(Optional.of(creator));
		when(employeeRepository.findById(10L)).thenReturn(Optional.of(creator));
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subject));
		when(employeeRepository.findByEmailIgnoreCase("setter@example.com")).thenReturn(Optional.of(creator));
		when(employeeRepository.findDesignationNameByEmployeeId(20L)).thenReturn(Optional.of("Support Staff"));
		when(employeeRepository.findAll()).thenReturn(List.of());
		when(goalSheetService.getAllGoalSheets()).thenReturn(List.of());

		ExtendedModelMap model = new ExtendedModelMap();
		String view = controller.viewGoalSheet(1L, model, () -> "SETTER001");

		assertEquals("goalsheet/goal-sheet-view", view);
		GoalSheetDTO renderedSheet = (GoalSheetDTO) model.getAttribute("goalSheet");
		assertEquals("Goal Sheet Creator", renderedSheet.getCreatorName());
		assertEquals("Manager", renderedSheet.getCreatorDesignation());
		assertEquals("Operations", renderedSheet.getCreatorDepartmentName());
		assertEquals(GoalSheetFinancialYear.nextFinancialYear(), model.getAttribute("financialYear"));
	}

	@Test
	void resolvesEmployeeByLoginIdWhenAccountEmailNoLongerMatchesDirectory() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalSheetPermissionService permissionService = mock(GoalSheetPermissionService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		GoalRepository goalRepository = mock(GoalRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				mock(GoalService.class),
				permissionService,
				mock(PerformanceCycleRepository.class),
				mock(RatingScaleRepository.class),
				mock(DesignationGroupingService.class),
				mock(EmployeeGroupService.class),
				mock(EmployeeService.class),
				employeeRepository,
				goalRepository,
				userRepository);

		User user = new User();
		user.setEmailAddress("old.address@example.com");
		when(userRepository.findByUsername("EMP001")).thenReturn(Optional.of(user));
		Employee employee = new Employee();
		employee.setId(42L);
		when(employeeRepository.findByEmployeeCodeIgnoreCase("EMP001")).thenReturn(Optional.of(employee));
		when(employeeRepository.findByManagerId(42L)).thenReturn(List.of());
		when(goalRepository.findByAssignedEmployeeId(42L)).thenReturn(List.of());
		when(goalSheetService.getAllGoalSheets()).thenReturn(List.of());

		String view = controller.showAllGoalSheets(new ExtendedModelMap(), () -> "EMP001");

		assertEquals("goalsheet/goal-sheet-list", view);
		verify(employeeRepository).findByEmployeeCodeIgnoreCase("EMP001");
		verify(employeeRepository, never()).findByEmailIgnoreCase("old.address@example.com");
	}

	@Test
	void individualMustSubmitCompletionAndSelfRatingBeforeCreatorCanRate() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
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
				employeeRepository,
				mock(GoalRepository.class),
				userRepository);

		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(20L);
		sheet.setSupervisorId(10L);
		sheet.setCreatedBy("SETTER001");
		sheet.setTemplateCode("STANDARD");
		sheet.setStatus(ApplicationStatus.ACCEPTED);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		GoalDTO goal = new GoalDTO();
		goal.setId(2L);
		goal.setGoalSheetId(1L);
		goal.setEmployeeReviewStatus(GoalReviewStatus.ACCEPTED);
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		goal.setSelfRatingScaleId(5L);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of(goal));
		when(goalService.getNextGoalCode()).thenReturn("GOAL-2026001");

		User user = new User();
		user.setEmailAddress("setter@example.com");
		when(userRepository.findByUsername("SETTER001")).thenReturn(Optional.of(user));
		Employee creator = new Employee();
		creator.setId(10L);
		creator.setEmployeeCode("SETTER001");
		Employee subject = new Employee();
		subject.setId(20L);
		when(employeeRepository.findByEmployeeCodeIgnoreCase("SETTER001")).thenReturn(Optional.of(creator));
		when(employeeRepository.findByEmailIgnoreCase("setter@example.com")).thenReturn(Optional.of(subject));
		when(employeeRepository.findById(10L)).thenReturn(Optional.of(creator));
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subject));
		when(employeeRepository.findDesignationNameByEmployeeId(20L)).thenReturn(Optional.of("Analyst"));
		when(employeeRepository.findAll()).thenReturn(List.of());

		ExtendedModelMap model = new ExtendedModelMap();
		controller.viewGoalSheet(1L, model, () -> "SETTER001");

		assertEquals(Boolean.TRUE, model.getAttribute("canSubmitForAppraisal"));
		assertTrue(((java.util.Set<?>) model.getAttribute("canRateGoalIds")).isEmpty());

		sheet.setStatus(ApplicationStatus.IN_PROGRESS);
		model = new ExtendedModelMap();
		controller.viewGoalSheet(1L, model, () -> "SETTER001");

		assertEquals(Boolean.FALSE, model.getAttribute("canSubmitForAppraisal"));
		assertTrue(((java.util.Set<?>) model.getAttribute("canRateGoalIds")).contains(2L));
	}
}
