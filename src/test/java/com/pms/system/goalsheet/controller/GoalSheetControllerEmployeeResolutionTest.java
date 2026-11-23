package com.pms.system.goalsheet.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.KpiStatus;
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
import com.pms.system.user.entity.Role;
import com.pms.system.user.repository.UserRepository;

class GoalSheetControllerEmployeeResolutionTest {

	@Test
	void boardCanAcceptSubmittedCorporateScorecardButCompanySecretaryCannot() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		GoalSheetController controller = createController(goalSheetService, goalService, employeeService,
				employeeRepository, userRepository);
		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setCreatedBy("OSM01");
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		sheet.setStatus(ApplicationStatus.SUBMITTED);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of());
		when(goalService.getNextGoalCode()).thenReturn("GOAL-TEST");
		when(goalService.getActiveBscPerspectives()).thenReturn(List.of());
		when(employeeService.getAllEmployees()).thenReturn(List.of());
		when(employeeRepository.findAll()).thenReturn(List.of());
		when(userRepository.findByUsername("BOARD01")).thenReturn(Optional.of(userWithRole("BOARD")));
		when(userRepository.findByUsername("CS01")).thenReturn(Optional.of(userWithRole("COMPANY_SECRETARY")));

		ExtendedModelMap boardModel = new ExtendedModelMap();
		controller.viewGoalSheet(1L, boardModel, () -> "BOARD01");
		assertTrue((Boolean) boardModel.getAttribute("canApproveCorporateScorecard"));

		ExtendedModelMap companySecretaryModel = new ExtendedModelMap();
		controller.viewGoalSheet(1L, companySecretaryModel, () -> "CS01");
		assertFalse((Boolean) companySecretaryModel.getAttribute("canApproveCorporateScorecard"));
	}

	@Test
	void corporateScorecardSetterCanSubmitDraftWithoutAnEmployeeOwner() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		GoalSheetController controller = createController(goalSheetService, goalService, employeeService,
				employeeRepository, userRepository);
		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setCreatedBy("OSM01");
		sheet.setTemplateCode("CorporateScorecard_Assessment");
		sheet.setStatus(ApplicationStatus.DRAFT);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of());
		when(goalService.getNextGoalCode()).thenReturn("GOAL-TEST");
		when(goalService.getActiveBscPerspectives()).thenReturn(List.of());
		when(employeeService.getAllEmployees()).thenReturn(List.of());
		when(employeeRepository.findAll()).thenReturn(List.of());
		when(userRepository.findByUsername("OSM01")).thenReturn(Optional.of(userWithRole("OSM")));

		ExtendedModelMap model = new ExtendedModelMap();
		controller.viewGoalSheet(1L, model, () -> "OSM01");
		assertTrue((Boolean) model.getAttribute("canSubmitCorporateScorecardForApproval"));

		assertEquals("redirect:/goal-sheets/all", controller.submitGoalSheetFromList(1L, () -> "OSM01",
				new RedirectAttributesModelMap()));
		verify(goalSheetService).submitGoalSheet(1L);
	}

	@Test
	void assignedAppraiserSeesAndCanRateOnlyTheirAssignedGoals() {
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

		User user = new User();
		user.setEmailAddress("appraiser@example.com");
		when(userRepository.findByUsername("APPRAISER01")).thenReturn(Optional.of(user));
		Employee appraiser = new Employee();
		appraiser.setId(30L);
		when(employeeRepository.findAllByEmailIgnoreCase("appraiser@example.com"))
				.thenReturn(List.of(appraiser));
		Employee subject = new Employee();
		subject.setId(20L);
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subject));
		when(employeeRepository.findDesignationNameByEmployeeId(20L))
				.thenReturn(Optional.of("Chief Financial Officer"));

		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(20L);
		sheet.setStatus(ApplicationStatus.APPROVED);
		sheet.setTemplateCode("STANDARD");
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		GoalDTO assignedGoal = rateableGoal(2L, 1L, 30L);
		assignedGoal.setStatus(KpiStatus.COMPLETED);
		assignedGoal.setEmployeeCompletionSavedAt(null);
		GoalDTO anotherAppraiserGoal = rateableGoal(3L, 1L, 31L);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of(assignedGoal, anotherAppraiserGoal));
		when(goalService.getNextGoalCode()).thenReturn("GOAL-TEST");
		when(goalService.getActiveBscPerspectives()).thenReturn(List.of());

		ExtendedModelMap model = new ExtendedModelMap();
		java.security.Principal principal = () -> "APPRAISER01";
		String view = controller.viewGoalSheet(1L, model, principal);

		assertEquals("goalsheet/goal-sheet-view", view);
		assertEquals(List.of(assignedGoal), model.getAttribute("goals"));
		assertEquals(java.util.Set.of(2L), model.getAttribute("canRateGoalIds"));
		assertEquals(List.of(assignedGoal), ((GoalSheetDTO) model.getAttribute("goalSheet")).getGoals());

		when(goalService.getGoalById(2L)).thenReturn(assignedGoal);
		when(goalService.getGoalById(3L)).thenReturn(anotherAppraiserGoal);
		assertEquals("redirect:/goal-sheets/view/1",
				controller.rateGoal(1L, 2L, 5L, principal, new RedirectAttributesModelMap()));
		verify(goalService).updateGoalRating(1L, 2L, 5L);

		ResponseStatusException denied = assertThrows(ResponseStatusException.class,
				() -> controller.rateGoal(1L, 3L, 5L, principal, new RedirectAttributesModelMap()));
		assertEquals(403, denied.getStatusCode().value());
	}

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
		sheet.setApprovedBy("APPROVER001");
		sheet.setTemplateCode("STANDARD");
		sheet.setStatus(ApplicationStatus.DRAFT);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of());
		when(goalService.getNextGoalCode()).thenReturn("GOAL-2026001");
		when(employeeService.getAllEmployees()).thenReturn(List.of());

		User user = new User();
		user.setEmailAddress("setter@example.com");
		when(userRepository.findByUsername("SETTER001")).thenReturn(Optional.of(user));
		User approverUser = new User();
		approverUser.setEmailAddress("approver@example.com");
		when(userRepository.findByUsername("APPROVER001")).thenReturn(Optional.of(approverUser));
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
		Employee approver = new Employee();
		approver.setId(11L);
		approver.setEmployeeCode("APPROVER001");
		approver.setEmployeeName("Actual Approver");
		approver.setPositionJobTitle("Director");
		approver.setDepartment("Finance");
		when(employeeRepository.findByEmployeeCodeIgnoreCase("APPROVER001")).thenReturn(Optional.of(approver));
		when(employeeRepository.findById(10L)).thenReturn(Optional.of(creator));
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subject));
		when(employeeRepository.findAllByEmailIgnoreCase("setter@example.com")).thenReturn(List.of(creator));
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
		assertEquals("Actual Approver", renderedSheet.getApproverName());
		assertEquals("Director", renderedSheet.getApproverDesignation());
		assertEquals("Finance", renderedSheet.getApproverDepartmentName());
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
	void assignedAppraiserCanRateAcceptedReadyGoalsWithoutWaitingForSheetSubmission() {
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
		sheet.setSupervisorId(40L);
		sheet.setCreatedBy("CREATOR01");
		sheet.setTemplateCode("STANDARD");
		sheet.setStatus(ApplicationStatus.ACCEPTED);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		GoalDTO goal = new GoalDTO();
		goal.setId(2L);
		goal.setGoalSheetId(1L);
		goal.setAssignedEmployeeId(10L);
		goal.setEmployeeReviewStatus(GoalReviewStatus.ACCEPTED);
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		goal.setSelfRatingScaleId(5L);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of(goal));
		when(goalService.getGoalById(2L)).thenReturn(goal);
		when(goalService.getNextGoalCode()).thenReturn("GOAL-2026001");

		User user = new User();
		user.setEmailAddress("appraiser@example.com");
		when(userRepository.findByUsername("APPRAISER01")).thenReturn(Optional.of(user));
		Employee appraiser = new Employee();
		appraiser.setId(10L);
		appraiser.setEmployeeCode("APPRAISER01");
		Employee subject = new Employee();
		subject.setId(20L);
		when(employeeRepository.findAllByEmailIgnoreCase("appraiser@example.com")).thenReturn(List.of(appraiser));
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subject));
		when(employeeRepository.findDesignationNameByEmployeeId(20L))
				.thenReturn(Optional.of("Chief Finance Officer"));
		when(employeeRepository.findAll()).thenReturn(List.of());

		ExtendedModelMap model = new ExtendedModelMap();
		java.security.Principal principal = () -> "APPRAISER01";
		controller.viewGoalSheet(1L, model, principal);

		assertTrue(((java.util.Set<?>) model.getAttribute("canRateGoalIds")).contains(2L));
		assertEquals("redirect:/goal-sheets/view/1", controller.rateGoal(
				1L, 2L, 5L, principal, new RedirectAttributesModelMap()));
		verify(goalService).updateGoalRating(1L, 2L, 5L);

		sheet.setStatus(ApplicationStatus.IN_PROGRESS);
		model = new ExtendedModelMap();
		controller.viewGoalSheet(1L, model, principal);

		assertTrue(((java.util.Set<?>) model.getAttribute("canRateGoalIds")).contains(2L));
	}

	@Test
	void goalSheetCreatorCanApproveAllCompletedAppraiserRatings() {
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
		sheet.setSupervisorId(40L);
		sheet.setCreatedBy("CREATOR01");
		sheet.setTemplateCode("STANDARD");
		sheet.setStatus(ApplicationStatus.ACCEPTED);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		GoalDTO goal = rateableGoal(2L, 1L, 30L);
		goal.setRatingScaleId(5L);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of(goal));
		when(goalService.getNextGoalCode()).thenReturn("GOAL-TEST");
		User user = new User();
		user.setEmailAddress("creator@example.com");
		when(userRepository.findByUsername("CREATOR01")).thenReturn(Optional.of(user));
		Employee creator = new Employee();
		creator.setId(50L);
		when(employeeRepository.findAllByEmailIgnoreCase("creator@example.com")).thenReturn(List.of(creator));
		Employee subject = new Employee();
		subject.setId(20L);
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subject));
		when(employeeRepository.findDesignationNameByEmployeeId(20L))
				.thenReturn(Optional.of("Chief, Finance"));

		java.security.Principal principal = () -> "CREATOR01";
		ExtendedModelMap model = new ExtendedModelMap();
		controller.viewGoalSheet(1L, model, principal);

		assertEquals(Boolean.TRUE, model.getAttribute("canApproveFinalAppraisal"));
		assertEquals("redirect:/goal-sheets/view/1", controller.approveFinalAppraisal(
				1L, principal, new RedirectAttributesModelMap()));
		verify(goalSheetService).approveFinalAppraisal(1L);
	}

	@Test
	void employeeLookupDoesNotExposeGoalSheetsOutsideActorScope() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				mock(GoalService.class),
				mock(GoalSheetPermissionService.class),
				mock(PerformanceCycleRepository.class),
				mock(RatingScaleRepository.class),
				mock(DesignationGroupingService.class),
				mock(EmployeeGroupService.class),
				mock(EmployeeService.class),
				employeeRepository,
				mock(GoalRepository.class),
				userRepository);

		User user = new User();
		user.setEmailAddress("outsider@example.com");
		when(userRepository.findByUsername("OUTSIDER")).thenReturn(Optional.of(user));
		Employee actor = new Employee();
		actor.setId(42L);
		when(employeeRepository.findByEmployeeCodeIgnoreCase("OUTSIDER")).thenReturn(Optional.of(actor));
		Employee subject = new Employee();
		subject.setId(20L);
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subject));
		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(20L);
		sheet.setSupervisorId(10L);
		when(goalSheetService.getByEmployeeId(20L)).thenReturn(List.of(sheet));

		var response = controller.getByEmployeeId(20L, () -> "OUTSIDER");

		assertTrue(response.getBody().isEmpty());
	}

	@Test
	void nonAdministratorCannotDeactivateGoalSheet() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		UserRepository userRepository = mock(UserRepository.class);
		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				mock(GoalService.class),
				mock(GoalSheetPermissionService.class),
				mock(PerformanceCycleRepository.class),
				mock(RatingScaleRepository.class),
				mock(DesignationGroupingService.class),
				mock(EmployeeGroupService.class),
				mock(EmployeeService.class),
				mock(EmployeeRepository.class),
				mock(GoalRepository.class),
				userRepository);
		when(userRepository.findByUsername("EMP001")).thenReturn(Optional.of(new User()));

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> controller.deactivateGoalSheet(1L, () -> "EMP001"));

		assertEquals(403, exception.getStatusCode().value());
		verify(goalSheetService, never()).deactivateGoalSheet(1L);
	}

	@Test
	void verticalDirectorCanViewGoalSheetsWithinTheirVertical() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				mock(GoalService.class),
				mock(GoalSheetPermissionService.class),
				mock(PerformanceCycleRepository.class),
				mock(RatingScaleRepository.class),
				mock(DesignationGroupingService.class),
				mock(EmployeeGroupService.class),
				mock(EmployeeService.class),
				employeeRepository,
				mock(GoalRepository.class),
				userRepository);
		User user = new User();
		Role directorRole = new Role();
		directorRole.setRoleName("VERTICAL_DIRECTOR");
		user.addRole(directorRole);
		when(userRepository.findByUsername("DIRECTOR001")).thenReturn(Optional.of(user));
		Employee director = new Employee();
		director.setId(10L);
		director.setVerticalCode("VERTICAL-A");
		when(employeeRepository.findByEmployeeCodeIgnoreCase("DIRECTOR001")).thenReturn(Optional.of(director));
		Employee subordinate = new Employee();
		subordinate.setId(20L);
		subordinate.setVerticalCode("VERTICAL-A");
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subordinate));
		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(20L);
		when(goalSheetService.getByEmployeeId(20L)).thenReturn(List.of(sheet));

		var response = controller.getByEmployeeId(20L, () -> "DIRECTOR001");

		assertEquals(List.of(sheet), response.getBody());
	}

	private GoalDTO rateableGoal(Long id, Long goalSheetId, Long assignedEmployeeId) {
		GoalDTO goal = new GoalDTO();
		goal.setId(id);
		goal.setGoalSheetId(goalSheetId);
		goal.setAssignedEmployeeId(assignedEmployeeId);
		goal.setEmployeeReviewStatus(GoalReviewStatus.ACCEPTED);
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		return goal;
	}

	private GoalSheetController createController(GoalSheetService goalSheetService, GoalService goalService,
			EmployeeService employeeService, EmployeeRepository employeeRepository, UserRepository userRepository) {
		return new GoalSheetController(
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
	}

	private User userWithRole(String roleName) {
		User user = new User();
		Role role = new Role();
		role.setRoleName(roleName);
		user.addRole(role);
		return user;
	}
}
