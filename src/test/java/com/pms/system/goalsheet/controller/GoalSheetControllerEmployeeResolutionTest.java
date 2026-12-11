package com.pms.system.goalsheet.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.AppraisalCycleType;
import com.pms.system.enums.KpiStatus;
import com.pms.system.enums.PerformanceCycleStatus;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.enums.GoalReviewStatus;
import com.pms.system.goal.service.GoalService;
import com.pms.system.goalsheet.GoalSheetApprovalRoutingService;
import com.pms.system.goalsheet.GoalSheetFinancialYear;
import com.pms.system.goalsheet.service.GoalSheetExportService;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.master.service.GoalSheetPermissionService;
import com.pms.system.master.service.ExecutiveGoalSheetSetterService;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.EmployeeDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformanceCycleAppraisalPeriod;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.user.entity.User;
import com.pms.system.user.entity.Role;
import com.pms.system.user.repository.UserRepository;

class GoalSheetControllerEmployeeResolutionTest {

	@Test
	void roleWithOnlyGoalSheetCreationPermissionCannotUseCorporateScorecard() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		GoalSheetPermissionService permissionService = mock(GoalSheetPermissionService.class);
		GoalSheetController controller = createFormController(goalSheetService, goalService, employeeService,
				employeeRepository, userRepository, permissionService);

		User user = userWithRole("GOAL_SHEET_SETTER");
		user.setEmailAddress("setter@example.com");
		when(userRepository.findByUsername("SETTER01")).thenReturn(Optional.of(user));
		when(permissionService.canCreateGoalSheet(user)).thenReturn(true);
		Employee setter = employeeEntity(10L, "SETTER", "Setter", null, null, null, null);
		when(employeeRepository.findAllByEmailIgnoreCase("setter@example.com")).thenReturn(List.of(setter));
		when(employeeRepository.findAll()).thenReturn(List.of(setter));
		when(employeeService.getAllEmployees()).thenReturn(List.of());

		ExtendedModelMap formModel = new ExtendedModelMap();
		controller.showGoalSheetForm(formModel, () -> "SETTER01");
		assertFalse((Boolean) formModel.getAttribute("canCreateCorporateScorecard"));

		GoalSheetDTO corporateScorecard = new GoalSheetDTO();
		corporateScorecard.setTemplateCode("CorporateScorecard_Assessment");
		ResponseStatusException denied = assertThrows(ResponseStatusException.class,
				() -> controller.saveGoalSheet(corporateScorecard,
						new BeanPropertyBindingResult(corporateScorecard, "goalSheet"),
						new ExtendedModelMap(), new RedirectAttributesModelMap(), () -> "SETTER01"));
		assertEquals(403, denied.getStatusCode().value());

		GoalSheetDTO existingCorporateScorecard = new GoalSheetDTO();
		existingCorporateScorecard.setId(60L);
		existingCorporateScorecard.setCreatedBy("SETTER01");
		existingCorporateScorecard.setTemplateCode("CorporateScorecard_Assessment");
		GoalSheetDTO standardSheet = new GoalSheetDTO();
		standardSheet.setId(61L);
		standardSheet.setCreatedBy("SETTER01");
		standardSheet.setTemplateCode("STANDARD");
		when(goalSheetService.getActiveGoalSheets()).thenReturn(List.of(existingCorporateScorecard, standardSheet));
		when(goalSheetService.getGoalSheetById(60L)).thenReturn(existingCorporateScorecard);
		assertEquals(List.of(standardSheet),
				controller.getActiveGoalSheets(() -> "SETTER01").getBody());
		ResponseStatusException viewDenied = assertThrows(ResponseStatusException.class,
				() -> controller.viewGoalSheet(60L, new ExtendedModelMap(), () -> "SETTER01"));
		assertEquals(403, viewDenied.getStatusCode().value());
	}

	@Test
	void configuredExecutiveSetterCanCreateCorporateScorecards() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		GoalSheetPermissionService permissionService = mock(GoalSheetPermissionService.class);
		ExecutiveGoalSheetSetterService setterService = mock(ExecutiveGoalSheetSetterService.class);
		GoalSheetController controller = createFormController(goalSheetService, goalService, employeeService,
				employeeRepository, userRepository, permissionService, setterService);

		User user = userWithRole("EXECUTIVE_GOAL_SHEET_SETTER");
		when(userRepository.findByUsername("EXECSETTER01")).thenReturn(Optional.of(user));
		when(setterService.canSetAny(user)).thenReturn(true);
		when(employeeService.getAllEmployees()).thenReturn(List.of());
		GoalSheetDTO created = new GoalSheetDTO();
		created.setId(52L);
		when(goalSheetService.createGoalSheet(org.mockito.ArgumentMatchers.any(GoalSheetDTO.class)))
				.thenReturn(created);

		ExtendedModelMap formModel = new ExtendedModelMap();
		controller.showGoalSheetForm(formModel, () -> "EXECSETTER01");
		assertTrue((Boolean) formModel.getAttribute("canCreateCorporateScorecard"));

		GoalSheetDTO corporateScorecard = new GoalSheetDTO();
		corporateScorecard.setTemplateCode("CorporateScorecard_Assessment");
		corporateScorecard.setSheetCode("CORP-2026");
		corporateScorecard.setSheetTitle("Corporate scorecard");
		assertEquals("redirect:/goal-sheets/edit/52?tab=goals",
				controller.saveGoalSheet(corporateScorecard,
						new BeanPropertyBindingResult(corporateScorecard, "goalSheet"),
						new ExtendedModelMap(), new RedirectAttributesModelMap(), () -> "EXECSETTER01"));
		verify(goalSheetService).createGoalSheet(corporateScorecard);
	}

	@Test
	void configuredExecutiveSetterStandardSheetIsScopedToCorporateOfficeExecutives() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		GoalSheetPermissionService permissionService = mock(GoalSheetPermissionService.class);
		ExecutiveGoalSheetSetterService setterService = mock(ExecutiveGoalSheetSetterService.class);
		GoalSheetController controller = createFormController(goalSheetService, goalService, employeeService,
				employeeRepository, userRepository, permissionService, setterService);

		User user = userWithRole("EXECUTIVE_GOAL_SHEET_SETTER");
		when(userRepository.findByUsername("EXECSETTER01")).thenReturn(Optional.of(user));
		when(setterService.canSetAny(user)).thenReturn(true);
		when(setterService.canSetFor(org.mockito.ArgumentMatchers.eq(user),
				org.mockito.ArgumentMatchers.any(Employee.class))).thenReturn(true);

		EmployeeDTO ceo = executiveEmployeeDto(101L, "CEO", "Chief Executive Officer", "CO-01", "Corporate Office");
		EmployeeDTO chief = executiveEmployeeDto(102L, "CHIEF", "Operations Chief", "CO-01", "Corporate Office");
		chief.setDesignationName("Senior Leadership");
		EmployeeDTO director = executiveEmployeeDto(103L, "DIRECTOR", "Finance Director", "CO-01", "Corporate Office");
		EmployeeDTO administrator = executiveEmployeeDto(104L, "ADMIN", "Office Administrator", "CO-01",
				"Corporate Office");
		EmployeeDTO branchDirector = executiveEmployeeDto(105L, "DIRECTOR", "Branch Director", "BR-01", "North");
		when(employeeService.getAllEmployees()).thenReturn(List.of(ceo, chief, director, administrator, branchDirector));
		when(employeeRepository.findAll()).thenReturn(List.of(
				employeeEntity(101L, "CEO", "Chief Executive Officer", "CO-01", "Corporate Office", null, null),
				employeeEntity(102L, "CHIEF", "Operations Chief", "CO-01", "Corporate Office", null, null),
				employeeEntity(103L, "DIRECTOR", "Finance Director", "CO-01", "Corporate Office", null, null),
				employeeEntity(104L, "ADMIN", "Office Administrator", "CO-01", "Corporate Office", null, null),
				employeeEntity(105L, "DIRECTOR", "Branch Director", "BR-01", "North", null, null)));
		when(employeeRepository.findById(101L)).thenReturn(Optional.of(
				employeeEntity(101L, "CEO", "Chief Executive Officer", "CO-01", "Corporate Office", null, null)));
		when(employeeRepository.findById(102L)).thenReturn(Optional.of(
				employeeEntity(102L, "CHIEF", "Operations Chief", "CO-01", "Corporate Office", null, null)));
		when(employeeRepository.findById(103L)).thenReturn(Optional.of(
				employeeEntity(103L, "DIRECTOR", "Finance Director", "CO-01", "Corporate Office", null, null)));
		when(employeeRepository.findById(104L)).thenReturn(Optional.of(
				employeeEntity(104L, "ADMIN", "Office Administrator", "CO-01", "Corporate Office", null, null)));
		when(employeeRepository.findById(105L)).thenReturn(Optional.of(
				employeeEntity(105L, "DIRECTOR", "Branch Director", "BR-01", "North", null, null)));

		ExtendedModelMap model = new ExtendedModelMap();
		controller.showGoalSheetForm(model, () -> "EXECSETTER01");

		assertTrue((Boolean) model.getAttribute("executiveSetterCorporateOfficeScope"));
		assertEquals(List.of(101L, 102L, 103L), ((List<EmployeeDTO>) model.getAttribute("employees")).stream()
				.map(EmployeeDTO::getId).toList());
		assertEquals(java.util.Set.of("Chief Executive Officer", "Operations Chief", "Finance Director"),
				new java.util.HashSet<>(((java.util.Map<String, String>) model.getAttribute("designationOptions"))
						.values()));
		assertEquals(1, ((List<?>) model.getAttribute("branchOptions")).size());
		assertTrue(model.getAttribute("branchOptions").toString().contains("Corporate Office"));

		GoalSheetDTO corporateScorecard = new GoalSheetDTO();
		corporateScorecard.setId(63L);
		corporateScorecard.setCreatedBy("EXECSETTER01");
		corporateScorecard.setTemplateCode("CorporateScorecard_Assessment");
		corporateScorecard.setStatus(ApplicationStatus.DRAFT);
		when(goalSheetService.getGoalSheetById(63L)).thenReturn(corporateScorecard);
		when(goalService.getByGoalSheetId(63L)).thenReturn(List.of());
		ExtendedModelMap corporateScorecardModel = new ExtendedModelMap();
		controller.editGoalSheet(63L, false, corporateScorecardModel, () -> "EXECSETTER01");
		assertTrue((Boolean) corporateScorecardModel.getAttribute("executiveSetterCorporateOfficeScope"));
		assertEquals(List.of(101L, 102L, 103L), ((List<EmployeeDTO>) corporateScorecardModel.getAttribute("employees"))
				.stream().map(EmployeeDTO::getId).toList());
		assertEquals(java.util.Set.of("Chief Executive Officer", "Operations Chief", "Finance Director"),
				new java.util.HashSet<>(((java.util.Map<String, String>) corporateScorecardModel
						.getAttribute("designationOptions")).values()));

		GoalSheetDTO createdSheet = new GoalSheetDTO();
		createdSheet.setId(62L);
		when(goalSheetService.createGoalSheet(org.mockito.ArgumentMatchers.any(GoalSheetDTO.class)))
				.thenReturn(createdSheet);
		GoalSheetDTO corporateOfficeExecutiveSheet = new GoalSheetDTO();
		corporateOfficeExecutiveSheet.setTemplateCode("STANDARD");
		corporateOfficeExecutiveSheet.setEmployeeId(101L);
		assertEquals("redirect:/goal-sheets/edit/62?tab=goals",
				controller.saveGoalSheet(corporateOfficeExecutiveSheet,
						new BeanPropertyBindingResult(corporateOfficeExecutiveSheet, "goalSheet"),
						new ExtendedModelMap(), new RedirectAttributesModelMap(), () -> "EXECSETTER01"));
		verify(goalSheetService).createGoalSheet(corporateOfficeExecutiveSheet);

		GoalSheetDTO outsideOfficeSheet = new GoalSheetDTO();
		outsideOfficeSheet.setTemplateCode("STANDARD");
		outsideOfficeSheet.setEmployeeId(105L);
		ResponseStatusException denied = assertThrows(ResponseStatusException.class,
				() -> controller.saveGoalSheet(outsideOfficeSheet,
						new BeanPropertyBindingResult(outsideOfficeSheet, "goalSheet"),
						new ExtendedModelMap(), new RedirectAttributesModelMap(), () -> "EXECSETTER01"));
		assertEquals(403, denied.getStatusCode().value());

		GoalSheetDTO nonExecutiveSheet = new GoalSheetDTO();
		nonExecutiveSheet.setTemplateCode("STANDARD");
		nonExecutiveSheet.setEmployeeId(104L);
		ResponseStatusException nonExecutiveDenied = assertThrows(ResponseStatusException.class,
				() -> controller.saveGoalSheet(nonExecutiveSheet,
						new BeanPropertyBindingResult(nonExecutiveSheet, "goalSheet"),
						new ExtendedModelMap(), new RedirectAttributesModelMap(), () -> "EXECSETTER01"));
		assertEquals(403, nonExecutiveDenied.getStatusCode().value());
	}

	@Test
	void branchManagerSeesAndCanAssignOnlyEmployeesInTheirBranch() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		GoalSheetPermissionService permissionService = mock(GoalSheetPermissionService.class);
		GoalSheetController controller = createFormController(goalSheetService, goalService, employeeService,
				employeeRepository, userRepository, permissionService);

		User user = userWithRole("BRANCH_MANAGER");
		user.setEmailAddress("branch.manager@example.com");
		when(userRepository.findByUsername("BRANCH01")).thenReturn(Optional.of(user));
		when(permissionService.canCreateGoalSheet(user)).thenReturn(true);
		Employee branchManager = new Employee();
		branchManager.setId(1L);
		branchManager.setDesignationCode("BRANCH-MANAGER");
		branchManager.setPositionJobTitle("Branch Manager");
		branchManager.setBranchCode("BR-01");
		branchManager.setBranch("North");
		when(employeeRepository.findAllByEmailIgnoreCase("branch.manager@example.com"))
				.thenReturn(List.of(branchManager));
		Employee directReport = employeeEntity(2L, "OFFICER", "Officer", "BR-01", "North",
				"BRANCH-MANAGER", "Branch Manager");
		Employee otherBranchSubject = employeeEntity(4L, "OFFICER-2", "Officer", "BR-02", "South",
				"OTHER-MANAGER", "Branch Manager");
		when(employeeRepository.findAll()).thenReturn(List.of(branchManager, directReport, otherBranchSubject));

		EmployeeDTO sameBranchEmployee = employeeDto(2L, "BR-01", "North");
		sameBranchEmployee.setDesignationCode("OFFICER");
		sameBranchEmployee.setDesignationName("Officer");
		EmployeeDTO otherBranchEmployee = employeeDto(3L, "BR-02", "South");
		otherBranchEmployee.setDesignationCode("CHIEF");
		otherBranchEmployee.setDesignationName("Chief");
		when(employeeService.getAllEmployees()).thenReturn(List.of(sameBranchEmployee, otherBranchEmployee));

		ExtendedModelMap model = new ExtendedModelMap();
		controller.showGoalSheetForm(model, () -> "BRANCH01");

		assertTrue((Boolean) model.getAttribute("branchScopedGoalSheetCreator"));
		assertEquals(List.of(2L), ((List<EmployeeDTO>) model.getAttribute("employees")).stream()
				.map(EmployeeDTO::getId).toList());
		assertEquals(java.util.Map.of("OFFICER", "Officer"), model.getAttribute("designationOptions"));
		assertEquals("OFFICER", ((java.util.Map<Long, String>) model.getAttribute("designationKeyByEmployeeId")).get(2L));

		GoalSheetDTO goalSheet = new GoalSheetDTO();
		goalSheet.setTemplateCode("STANDARD");
		goalSheet.setEmployeeId(4L);
		when(employeeRepository.findById(4L)).thenReturn(Optional.of(otherBranchSubject));

		ResponseStatusException denied = assertThrows(ResponseStatusException.class,
				() -> controller.saveGoalSheet(goalSheet,
						new BeanPropertyBindingResult(goalSheet, "goalSheet"),
						new ExtendedModelMap(), new RedirectAttributesModelMap(), () -> "BRANCH01"));
		assertEquals(403, denied.getStatusCode().value());
	}

	@Test
	void branchManagerSeesDistinctDesignationsPresentInTheirBranch() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		GoalSheetPermissionService permissionService = mock(GoalSheetPermissionService.class);
		GoalSheetController controller = createFormController(goalSheetService, goalService, employeeService,
				employeeRepository, userRepository, permissionService);

		User user = userWithRole("BRANCH_MANAGER");
		user.setEmailAddress("branch.manager@example.com");
		when(userRepository.findByUsername("BRANCH01")).thenReturn(Optional.of(user));
		when(permissionService.canCreateGoalSheet(user)).thenReturn(true);
		Employee branchManager = new Employee();
		branchManager.setId(1L);
		branchManager.setDesignationCode("BRANCH-MANAGER");
		branchManager.setPositionJobTitle("Branch Manager");
		branchManager.setBranchCode("BR-01");
		when(employeeRepository.findAllByEmailIgnoreCase("branch.manager@example.com"))
				.thenReturn(List.of(branchManager));
		when(employeeRepository.findAll()).thenReturn(List.of(
				employeeEntity(1L, "BRANCH-MANAGER", "Branch Manager", "BR-01", "North", null, null),
				employeeEntity(2L, "OFFICER-A", "Teller", "BR-01", "North", "BRANCH-MANAGER", "Branch Manager"),
				employeeEntity(3L, "OFFICER-B", "Support Officer", "BR-01", "North", "BRANCH-MANAGER", "Branch Manager"),
				employeeEntity(4L, "OFFICER-C", "Teller", "BR-01", "North", "BRANCH-MANAGER", "Branch Manager"),
				employeeEntity(5L, "OFFICER-C", "Officer", "BR-02", "South", "OTHER-MANAGER", "Branch Manager")));

		EmployeeDTO teller = employeeDto(2L, "BR-01", "North");
		teller.setDesignationCode("OFFICER-A");
		teller.setDesignationName("Teller");
		EmployeeDTO supportOfficer = employeeDto(3L, "BR-01", "North");
		supportOfficer.setDesignationCode("OFFICER-B");
		supportOfficer.setDesignationName("Support Officer");
		EmployeeDTO secondTeller = employeeDto(4L, "BR-01", "North");
		secondTeller.setDesignationCode("OFFICER-C");
		secondTeller.setDesignationName("Teller");
		EmployeeDTO otherBranchEmployee = employeeDto(5L, "BR-02", "South");
		otherBranchEmployee.setDesignationCode("OFFICER-C");
		when(employeeService.getAllEmployees())
				.thenReturn(List.of(teller, supportOfficer, secondTeller, otherBranchEmployee));

		ExtendedModelMap model = new ExtendedModelMap();
		controller.showGoalSheetForm(model, () -> "BRANCH01");

		assertEquals(List.of(2L, 3L, 4L), ((List<EmployeeDTO>) model.getAttribute("employees")).stream()
				.map(EmployeeDTO::getId).toList());
		assertEquals(java.util.Map.of("SUPPORT OFFICER", "Support Officer", "TELLER", "Teller"),
				model.getAttribute("designationOptions"));
		java.util.Map<Long, String> designationKeys =
				(java.util.Map<Long, String>) model.getAttribute("designationKeyByEmployeeId");
		assertEquals("TELLER", designationKeys.get(2L));
		assertEquals("SUPPORT OFFICER", designationKeys.get(3L));
		assertEquals("TELLER", designationKeys.get(4L));
		assertFalse(designationKeys.containsKey(5L));
	}

	@Test
	void chiefHrCanCreateGoalSheetsForAnyEmployeeAndChooseEligibleAppraisers() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		GoalSheetPermissionService permissionService = mock(GoalSheetPermissionService.class);
		GoalSheetController controller = createFormController(goalSheetService, goalService, employeeService,
				employeeRepository, userRepository, permissionService);

		User chiefHrUser = userWithRole("CHIEF_HR");
		chiefHrUser.setEmailAddress("chief.hr@example.com");
		when(userRepository.findByUsername("CHIEFHR01")).thenReturn(Optional.of(chiefHrUser));
		when(permissionService.canCreateGoalSheet(chiefHrUser)).thenReturn(true);

		Employee chiefHr = employeeEntity(10L, "CHIEF_HR", "Chief HR", null, null, null, null);
		Employee ceo = employeeEntity(99L, "CEO", "Chief Executive Officer", null, null, null, null);
		Employee employeeOutsideChiefHrHierarchy =
				employeeEntity(30L, "OFFICER", "Officer", "BR-02", "South", "OTHER-MANAGER", "Manager");
		when(employeeRepository.findAllByEmailIgnoreCase("chief.hr@example.com")).thenReturn(List.of(chiefHr));
		when(employeeRepository.findAll()).thenReturn(List.of(chiefHr, ceo, employeeOutsideChiefHrHierarchy));
		when(employeeRepository.findById(99L)).thenReturn(Optional.of(ceo));
		when(employeeRepository.findById(30L)).thenReturn(Optional.of(employeeOutsideChiefHrHierarchy));
		when(employeeRepository.findDesignationNameByEmployeeId(99L))
				.thenReturn(Optional.of("Chief Executive Officer"));
		when(employeeRepository.findDesignationNameByEmployeeId(10L)).thenReturn(Optional.of("Chief HR"));

		EmployeeDTO ceoDto = employeeDto(99L, null, null);
		ceoDto.setEmployeeCode("CEO01");
		ceoDto.setEmployeeName("Chief Executive Officer");
		ceoDto.setDesignationCode("CEO");
		ceoDto.setDesignationName("Chief Executive Officer");
		EmployeeDTO chiefHrDto = employeeDto(10L, null, null);
		chiefHrDto.setDesignationCode("CHIEF_HR");
		chiefHrDto.setDesignationName("Chief HR");
		EmployeeDTO outsideHierarchyDto = employeeDto(30L, "BR-02", "South");
		outsideHierarchyDto.setDesignationCode("OFFICER");
		outsideHierarchyDto.setDesignationName("Officer");
		when(employeeService.getAllEmployees()).thenReturn(List.of(chiefHrDto, ceoDto, outsideHierarchyDto));
		when(employeeService.getEmployeeById(99L)).thenReturn(ceoDto);

		GoalSheetDTO newSheet = new GoalSheetDTO();
		newSheet.setTemplateCode("STANDARD");
		newSheet.setEmployeeId(99L);
		ExtendedModelMap errorModel = new ExtendedModelMap();
		BeanPropertyBindingResult invalidBinding = new BeanPropertyBindingResult(newSheet, "goalSheet");
		invalidBinding.rejectValue("sheetTitle", "required");
		assertEquals("goalsheet/goal-sheet-form", controller.saveGoalSheet(newSheet, invalidBinding, errorModel,
				new RedirectAttributesModelMap(), () -> "CHIEFHR01"));
		assertEquals(List.of(10L, 99L, 30L), ((List<EmployeeDTO>) errorModel.getAttribute("employees")).stream()
				.map(EmployeeDTO::getId).toList());
		assertEquals(List.of(10L), ((List<EmployeeDTO>) errorModel.getAttribute("appraiserCandidates")).stream()
				.map(EmployeeDTO::getId).toList());

		newSheet.setSheetCode("CEO-GS-2026");
		newSheet.setSheetTitle("CEO Goals");
		GoalSheetDTO createdSheet = new GoalSheetDTO();
		createdSheet.setId(50L);
		when(goalSheetService.createGoalSheet(org.mockito.ArgumentMatchers.any(GoalSheetDTO.class)))
				.thenReturn(createdSheet);

		assertEquals("redirect:/goal-sheets/edit/50?tab=goals",
				controller.saveGoalSheet(newSheet, new BeanPropertyBindingResult(newSheet, "goalSheet"),
						new ExtendedModelMap(), new RedirectAttributesModelMap(), () -> "CHIEFHR01"));
		verify(goalSheetService).createGoalSheet(newSheet);

		GoalSheetDTO employeeSheet = new GoalSheetDTO();
		employeeSheet.setTemplateCode("STANDARD");
		employeeSheet.setEmployeeId(30L);
		employeeSheet.setSheetCode("EMPLOYEE-GS-2026");
		employeeSheet.setSheetTitle("Employee Goals");
		assertEquals("redirect:/goal-sheets/edit/50?tab=goals",
				controller.saveGoalSheet(employeeSheet, new BeanPropertyBindingResult(employeeSheet, "goalSheet"),
						new ExtendedModelMap(), new RedirectAttributesModelMap(), () -> "CHIEFHR01"));
		verify(goalSheetService).createGoalSheet(employeeSheet);
	}

	@Test
	void osmCanCreateCeoGoalSheetWithoutAnEmployeeProfile() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		GoalSheetPermissionService permissionService = mock(GoalSheetPermissionService.class);
		GoalSheetController controller = createFormController(goalSheetService, mock(GoalService.class), employeeService,
				employeeRepository, userRepository, permissionService);

		User osmUser = userWithRole("OSM");
		when(userRepository.findByUsername("OSM01")).thenReturn(Optional.of(osmUser));
		when(permissionService.canCreateGoalSheet(osmUser)).thenReturn(true);
		Employee ceo = employeeEntity(99L, "CEO", "Chief Executive Officer", null, null, null, null);
		when(employeeRepository.findById(99L)).thenReturn(Optional.of(ceo));
		EmployeeDTO ceoDto = employeeDto(99L, null, null);
		when(employeeService.getAllEmployees()).thenReturn(List.of(ceoDto));

		GoalSheetDTO newSheet = new GoalSheetDTO();
		newSheet.setTemplateCode("STANDARD");
		newSheet.setEmployeeId(99L);
		newSheet.setSheetCode("CEO-GS-2026");
		newSheet.setSheetTitle("CEO Goals");
		GoalSheetDTO createdSheet = new GoalSheetDTO();
		createdSheet.setId(51L);
		when(goalSheetService.createGoalSheet(org.mockito.ArgumentMatchers.any(GoalSheetDTO.class)))
				.thenReturn(createdSheet);

		assertEquals("redirect:/goal-sheets/edit/51?tab=goals",
				controller.saveGoalSheet(newSheet, new BeanPropertyBindingResult(newSheet, "goalSheet"),
						new ExtendedModelMap(), new RedirectAttributesModelMap(), () -> "OSM01"));
		assertNull(newSheet.getSupervisorId());
		verify(goalSheetService).createGoalSheet(newSheet);
	}

	@Test
	void chiefSeesOnlyDirectReportsAndTheirDesignations() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		GoalSheetPermissionService permissionService = mock(GoalSheetPermissionService.class);
		GoalSheetController controller = createFormController(goalSheetService, goalService, employeeService, employeeRepository,
				userRepository, permissionService);

		User user = userWithRole("CHIEF");
		user.setEmailAddress("chief@example.com");
		when(userRepository.findByUsername("CHIEF01")).thenReturn(Optional.of(user));
		when(permissionService.canCreateGoalSheet(user)).thenReturn(true);
		Employee chief = new Employee();
		chief.setId(10L);
		chief.setDesignationCode("CHIEF-CODE");
		chief.setPositionJobTitle("Division Chief");
		chief.setBranchCode("BR-01");
		when(employeeRepository.findAllByEmailIgnoreCase("chief@example.com")).thenReturn(List.of(chief));
		Employee manager = employeeEntity(11L, "MANAGER-CODE", "Manager", "BR-01", "North",
				"CHIEF-CODE", "Division Chief");
		Employee unrelatedEmployee = employeeEntity(12L, "OFFICER-CODE", "Officer", "BR-01", "North",
				"MANAGER-CODE", "Manager");
		when(employeeRepository.findAll()).thenReturn(List.of(chief, manager, unrelatedEmployee));
		EmployeeDTO managerDto = employeeDto(11L, "BR-01", "North");
		managerDto.setDesignationCode("MANAGER-CODE");
		managerDto.setDesignationName("Manager");
		EmployeeDTO unrelatedEmployeeDto = employeeDto(12L, "BR-01", "North");
		unrelatedEmployeeDto.setDesignationCode("OFFICER-CODE");
		unrelatedEmployeeDto.setDesignationName("Officer");
		when(employeeService.getAllEmployees()).thenReturn(List.of(managerDto, unrelatedEmployeeDto));
		ExtendedModelMap model = new ExtendedModelMap();
		controller.showGoalSheetForm(model, () -> "CHIEF01");

		assertFalse((Boolean) model.getAttribute("branchScopedGoalSheetCreator"));
		assertTrue((Boolean) model.getAttribute("hierarchyScopedGoalSheetCreator"));
		assertEquals(List.of(11L), ((List<EmployeeDTO>) model.getAttribute("employees")).stream()
				.map(EmployeeDTO::getId).toList());
		assertEquals(java.util.Map.of("MANAGER", "Manager"), model.getAttribute("designationOptions"));

		GoalSheetDTO goalSheet = new GoalSheetDTO();
		goalSheet.setTemplateCode("STANDARD");
		goalSheet.setEmployeeId(12L);
		when(employeeRepository.findById(12L)).thenReturn(Optional.of(unrelatedEmployee));
		ResponseStatusException denied = assertThrows(ResponseStatusException.class,
				() -> controller.saveGoalSheet(goalSheet,
						new BeanPropertyBindingResult(goalSheet, "goalSheet"),
						new ExtendedModelMap(), new RedirectAttributesModelMap(), () -> "CHIEF01"));
		assertEquals(403, denied.getStatusCode().value());
	}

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
	void boardCanOpenAndApproveChiefExecutivesStandardGoalSheetWithoutAnEmployeeProfile() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		GoalSheetController controller = createController(goalSheetService, goalService, employeeService,
				employeeRepository, userRepository);
		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(99L);
		sheet.setTemplateCode("STANDARD");
		sheet.setStatus(ApplicationStatus.SUBMITTED);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of());
		when(goalService.getNextGoalCode()).thenReturn("GOAL-TEST");
		when(goalService.getActiveBscPerspectives()).thenReturn(List.of());
		when(employeeService.getAllEmployees()).thenReturn(List.of());
		Employee ceo = new Employee();
		ceo.setId(99L);
		ceo.setPositionJobTitle("Chief Executive Officer");
		when(employeeRepository.findById(99L)).thenReturn(Optional.of(ceo));
		when(employeeRepository.findDesignationNameByEmployeeId(99L))
				.thenReturn(Optional.of("Chief Executive Officer"));
		when(employeeRepository.findAll()).thenReturn(List.of(ceo));
		when(userRepository.findByUsername("BOARD01")).thenReturn(Optional.of(userWithRole("BOARD")));

		ExtendedModelMap model = new ExtendedModelMap();
		controller.viewGoalSheet(1L, model, () -> "BOARD01");

		assertTrue((Boolean) model.getAttribute("canApproveStandardGoalSheet"));
		assertTrue((Boolean) model.getAttribute("finalReportingApproval"));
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
		EmployeeService employeeService = mock(EmployeeService.class);
		PerformanceCycleRepository performanceCycleRepository = ratingOpenCycleRepository(42L);
		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				goalService,
				mock(GoalSheetPermissionService.class),
				performanceCycleRepository,
				mock(RatingScaleRepository.class),
				employeeService,
				employeeRepository,
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));

		User user = new User();
		user.setEmailAddress("appraiser@example.com");
		when(userRepository.findByUsername("APPRAISER01")).thenReturn(Optional.of(user));
		Employee appraiser = new Employee();
		appraiser.setId(30L);
		when(employeeRepository.findAllByEmailIgnoreCase("appraiser@example.com"))
				.thenReturn(List.of(appraiser));
		Employee subject = new Employee();
		subject.setId(20L);
		subject.setPositionJobTitle("Chief Financial Officer");
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subject));
		when(employeeRepository.findDesignationNameByEmployeeId(20L))
				.thenReturn(Optional.of("Chief Financial Officer"));

		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(20L);
		sheet.setSupervisorId(null);
		sheet.setStatus(ApplicationStatus.IN_PROGRESS);
		sheet.setTemplateCode("STANDARD");
		sheet.setPerformanceCycleId(42L);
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
		verify(goalService).updateGoalRating(1L, 2L, 5L, principal.getName());

		ResponseStatusException denied = assertThrows(ResponseStatusException.class,
				() -> controller.rateGoal(1L, 3L, 5L, principal, new RedirectAttributesModelMap()));
		assertEquals(403, denied.getStatusCode().value());
	}

	@Test
	void goalSheetCreatorCanRateAndCannotEditTheirSubmittedRatingAgain() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		PerformanceCycleRepository performanceCycleRepository = ratingOpenCycleRepository(42L);
		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				goalService,
				mock(GoalSheetPermissionService.class),
				performanceCycleRepository,
				mock(RatingScaleRepository.class),
				employeeService,
				employeeRepository,
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));

		Employee subject = new Employee();
		subject.setId(20L);
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subject));
		when(employeeRepository.findDesignationNameByEmployeeId(20L))
				.thenReturn(Optional.of("Chief Financial Officer"));
		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(20L);
		sheet.setSupervisorId(40L);
		sheet.setCreatedBy("CREATOR01");
		sheet.setTemplateCode("STANDARD");
		sheet.setStatus(ApplicationStatus.IN_PROGRESS);
		sheet.setPerformanceCycleId(42L);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		GoalDTO goal = rateableGoal(2L, 1L, 30L);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of(goal));
		when(goalService.getGoalById(2L)).thenReturn(goal);
		when(goalService.getNextGoalCode()).thenReturn("GOAL-TEST");
		when(goalService.getActiveBscPerspectives()).thenReturn(List.of());
		when(employeeService.getAllEmployees()).thenReturn(List.of());

		java.security.Principal principal = () -> "CREATOR01";
		ExtendedModelMap model = new ExtendedModelMap();
		goal.setSelfRatingScaleId(null);
		controller.viewGoalSheet(1L, model, principal);

		assertEquals(java.util.Set.of(), model.getAttribute("canRateGoalIds"));
		goal.setSelfRatingScaleId(5L);
		model = new ExtendedModelMap();
		controller.viewGoalSheet(1L, model, principal);
		assertEquals(java.util.Set.of(2L), model.getAttribute("canRateGoalIds"));
		assertEquals("redirect:/goal-sheets/view/1", controller.rateGoal(
				1L, 2L, 5L, principal, new RedirectAttributesModelMap()));
		verify(goalService).updateGoalRating(1L, 2L, 5L, principal.getName());

		when(goalService.hasSubmittedAppraiserRating(2L, principal.getName())).thenReturn(true);
		model = new ExtendedModelMap();
		controller.viewGoalSheet(1L, model, principal);
		assertEquals(java.util.Set.of(), model.getAttribute("canRateGoalIds"));
		assertEquals(java.util.Set.of(2L), model.getAttribute("ratedByCurrentUserGoalIds"));
		assertEquals(403, assertThrows(ResponseStatusException.class,
				() -> controller.rateGoal(1L, 2L, 5L, principal, new RedirectAttributesModelMap()))
				.getStatusCode().value());
	}

	@Test
	void seniorAuthorityCanRateOnlyGoalsInTheirReportingHierarchy() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		PerformanceCycleRepository performanceCycleRepository = ratingOpenCycleRepository(42L);
		GoalSheetApprovalRoutingService approvalRoutingService = mock(GoalSheetApprovalRoutingService.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				goalService,
				mock(GoalSheetPermissionService.class),
				performanceCycleRepository,
				mock(RatingScaleRepository.class),
				employeeService,
				employeeRepository,
				mock(GoalRepository.class),
				userRepository,
				approvalRoutingService,
				mock(ExecutiveGoalSheetSetterService.class));

		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(20L);
		sheet.setSupervisorId(40L);
		sheet.setCreatedBy("CREATOR01");
		sheet.setTemplateCode("STANDARD");
		sheet.setStatus(ApplicationStatus.IN_PROGRESS);
		sheet.setPerformanceCycleId(42L);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		Employee subject = new Employee();
		subject.setId(20L);
		Employee chief = new Employee();
		chief.setId(40L);
		chief.setPositionJobTitle("Chief Operations Officer");
		when(employeeRepository.findById(40L)).thenReturn(Optional.of(chief));
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subject));
		when(employeeRepository.findDesignationNameByEmployeeId(20L))
				.thenReturn(Optional.of("Chief Financial Officer"));
		when(approvalRoutingService.getApprovalChain(subject)).thenReturn(List.of(chief));

		User chiefUser = new User();
		chiefUser.setEmailAddress("chief@example.com");
		when(userRepository.findByUsername("CHIEF01")).thenReturn(Optional.of(chiefUser));
		when(employeeRepository.findAllByEmailIgnoreCase("chief@example.com")).thenReturn(List.of(chief));
		User otherChiefUser = new User();
		otherChiefUser.setEmailAddress("other-chief@example.com");
		when(userRepository.findByUsername("OTHERCHIEF")).thenReturn(Optional.of(otherChiefUser));
		Employee otherChief = new Employee();
		otherChief.setId(50L);
		otherChief.setPositionJobTitle("Chief Risk Officer");
		when(employeeRepository.findAllByEmailIgnoreCase("other-chief@example.com")).thenReturn(List.of(otherChief));

		GoalDTO goal = rateableGoal(2L, 1L, 30L);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of(goal));
		when(goalService.getGoalById(2L)).thenReturn(goal);
		when(goalService.getNextGoalCode()).thenReturn("GOAL-TEST");
		when(goalService.getActiveBscPerspectives()).thenReturn(List.of());
		when(employeeService.getAllEmployees()).thenReturn(List.of());

		java.security.Principal chiefPrincipal = () -> "CHIEF01";
		ExtendedModelMap model = new ExtendedModelMap();
		controller.viewGoalSheet(1L, model, chiefPrincipal);
		assertEquals(java.util.Set.of(2L), model.getAttribute("canRateGoalIds"));
		assertEquals("redirect:/goal-sheets/view/1", controller.rateGoal(
				1L, 2L, 5L, chiefPrincipal, new RedirectAttributesModelMap()));

		ResponseStatusException denied = assertThrows(ResponseStatusException.class,
				() -> controller.rateGoal(1L, 2L, 5L, () -> "OTHERCHIEF", new RedirectAttributesModelMap()));
		assertEquals(403, denied.getStatusCode().value());
		verify(goalService).updateGoalRating(1L, 2L, 5L, chiefPrincipal.getName());
	}

	@Test
	void appraiserCannotRateWhenTheCycleIsOutsideItsRatingWindow() {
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
				ratingCycleRepository(42L, AppraisalCycleType.ANNUAL, PerformanceCycleStatus.IN_PROGRESS),
				mock(RatingScaleRepository.class),
				employeeService,
				employeeRepository,
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));

		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(20L);
		sheet.setCreatedBy("CREATOR01");
		sheet.setTemplateCode("STANDARD");
		sheet.setStatus(ApplicationStatus.IN_PROGRESS);
		sheet.setPerformanceCycleId(42L);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		GoalDTO goal = rateableGoal(2L, 1L, 30L);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of(goal));
		when(goalService.getGoalById(2L)).thenReturn(goal);
		when(goalService.getNextGoalCode()).thenReturn("GOAL-TEST");
		when(goalService.getActiveBscPerspectives()).thenReturn(List.of());
		when(employeeService.getAllEmployees()).thenReturn(List.of());

		ExtendedModelMap model = new ExtendedModelMap();
		java.security.Principal principal = () -> "CREATOR01";
		controller.viewGoalSheet(1L, model, principal);

		assertEquals(java.util.Set.of(), model.getAttribute("canRateGoalIds"));
		assertEquals(403, assertThrows(ResponseStatusException.class,
				() -> controller.rateGoal(1L, 2L, 5L, principal, new RedirectAttributesModelMap()))
				.getStatusCode().value());
		verify(goalService, never()).updateGoalRating(1L, 2L, 5L, principal.getName());
	}

	@Test
	void selfAssessmentControlsFollowTheSelectedCycleRatingWindow() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeService employeeService = mock(EmployeeService.class);
		PerformanceCycleRepository performanceCycleRepository = mock(PerformanceCycleRepository.class);
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setCycleType(AppraisalCycleType.MID_YEAR);
		cycle.setStatus(PerformanceCycleStatus.DRAFT);
		cycle.setActive(true);
		cycle.setAppraisalPeriods(currentAppraisalPeriods(AppraisalCycleType.MID_YEAR, true));
		when(performanceCycleRepository.findById(42L)).thenReturn(Optional.of(cycle));
		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				goalService,
				mock(GoalSheetPermissionService.class),
				performanceCycleRepository,
				mock(RatingScaleRepository.class),
				employeeService,
				employeeRepository,
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));

		User employeeUser = new User();
		employeeUser.setEmailAddress("employee@example.com");
		when(userRepository.findByUsername("EMP001")).thenReturn(Optional.of(employeeUser));
		Employee employee = new Employee();
		employee.setId(20L);
		employee.setEmployeeCode("EMP001");
		when(employeeRepository.findByEmployeeCodeIgnoreCase("EMP001")).thenReturn(Optional.of(employee));
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(employee));
		when(employeeService.getAllEmployees()).thenReturn(List.of());
		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(20L);
		sheet.setCreatedBy("EMP001");
		sheet.setStatus(ApplicationStatus.ACCEPTED);
		sheet.setTemplateCode("STANDARD");
		sheet.setPerformanceCycleId(42L);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		GoalDTO goal = rateableGoal(2L, 1L, 30L);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of(goal));
		when(goalService.getNextGoalCode()).thenReturn("GOAL-TEST");
		when(goalService.getActiveBscPerspectives()).thenReturn(List.of());
		java.security.Principal principal = () -> "EMP001";

		ExtendedModelMap midYearModel = new ExtendedModelMap();
		controller.viewGoalSheet(1L, midYearModel, principal);
		assertEquals(Boolean.TRUE, midYearModel.getAttribute("canSelfAssessGoals"));

		cycle.setStatus(PerformanceCycleStatus.APPRAISAL_OPEN);
		ExtendedModelMap stillOpenModel = new ExtendedModelMap();
		controller.viewGoalSheet(1L, stillOpenModel, principal);
		assertEquals(Boolean.TRUE, stillOpenModel.getAttribute("canSelfAssessGoals"));

		cycle.getAppraisalPeriods().forEach(period -> period.setEndDate(LocalDate.now().minusDays(1)));
		ExtendedModelMap closedModel = new ExtendedModelMap();
		controller.viewGoalSheet(1L, closedModel, principal);
		assertEquals(Boolean.FALSE, closedModel.getAttribute("canSelfAssessGoals"));
	}

	@Test
	void branchManagerCreatorCanApproveTheirSubmittedDirectReportSheet() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		GoalSheetController controller = createController(goalSheetService, mock(GoalService.class),
				mock(EmployeeService.class), employeeRepository, userRepository);

		User managerUser = new User();
		managerUser.setEmailAddress("branch.manager@example.com");
		when(userRepository.findByUsername("BRANCH01")).thenReturn(Optional.of(managerUser));
		Employee branchManager = new Employee();
		branchManager.setId(10L);
		branchManager.setPositionJobTitle("Branch Manager");
		when(employeeRepository.findAllByEmailIgnoreCase("branch.manager@example.com"))
				.thenReturn(List.of(branchManager));
		Employee subject = new Employee();
		subject.setId(20L);
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subject));
		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(20L);
		sheet.setSupervisorId(10L);
		sheet.setCreatedBy("BRANCH01");
		sheet.setTemplateCode("STANDARD");
		sheet.setStatus(ApplicationStatus.SUBMITTED);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);

		assertEquals(204, controller.approveGoalSheet(1L, "Reviewed", () -> "BRANCH01")
				.getStatusCode().value());
		verify(goalSheetService).approveGoalSheet(1L, "Reviewed");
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
				employeeService,
				employeeRepository,
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));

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
				mock(EmployeeService.class),
				employeeRepository,
				goalRepository,
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));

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
	void ceoAssignedAppraiserCanRateAfterAppraisalSubmission() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		PerformanceCycleRepository performanceCycleRepository = ratingOpenCycleRepository(42L);
		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				goalService,
				mock(GoalSheetPermissionService.class),
				performanceCycleRepository,
				mock(RatingScaleRepository.class),
				mock(EmployeeService.class),
				employeeRepository,
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));

		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(20L);
		sheet.setSupervisorId(null);
		sheet.setCreatedBy("CREATOR01");
		sheet.setTemplateCode("STANDARD");
		sheet.setStatus(ApplicationStatus.IN_PROGRESS);
		sheet.setPerformanceCycleId(42L);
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
		subject.setPositionJobTitle("Chief Executive Officer");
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
		verify(goalService).updateGoalRating(1L, 2L, 5L, principal.getName());

		model = new ExtendedModelMap();
		controller.viewGoalSheet(1L, model, principal);
		assertTrue(((java.util.Set<?>) model.getAttribute("canRateGoalIds")).contains(2L));
	}

	@Test
	void branchManagerRatesThenMustApproveBeforeForwardingAppraisal() {
		GoalSheetService goalSheetService = mock(GoalSheetService.class);
		GoalService goalService = mock(GoalService.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		UserRepository userRepository = mock(UserRepository.class);
		PerformanceCycleRepository performanceCycleRepository = ratingOpenCycleRepository(42L);
		GoalSheetApprovalRoutingService routingService = mock(GoalSheetApprovalRoutingService.class);
		GoalSheetController controller = new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				goalService,
				mock(GoalSheetPermissionService.class),
				performanceCycleRepository,
				mock(RatingScaleRepository.class),
				mock(EmployeeService.class),
				employeeRepository,
				mock(GoalRepository.class),
				userRepository,
				routingService,
				mock(ExecutiveGoalSheetSetterService.class));

		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(20L);
		sheet.setSupervisorId(40L);
		sheet.setCreatedBy("SETTER01");
		sheet.setTemplateCode("STANDARD");
		sheet.setStatus(ApplicationStatus.ACCEPTED);
		sheet.setPerformanceCycleId(42L);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		GoalDTO goal = rateableGoal(2L, 1L, 30L);
		goal.setStatus(com.pms.system.enums.KpiStatus.COMPLETED);
		goal.setProgressPercentage(100.0);
		goal.setEmployeeCompletionSavedAt(null);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of(goal));
		when(goalService.getGoalById(2L)).thenReturn(goal);
		when(goalService.getNextGoalCode()).thenReturn("GOAL-TEST");
		User user = new User();
		user.setEmailAddress("manager@example.com");
		when(userRepository.findByUsername("MANAGER01")).thenReturn(Optional.of(user));
		Employee manager = new Employee();
		manager.setId(40L);
		manager.setEmployeeName("Manager");
		manager.setPositionJobTitle("Branch Manager");
		when(employeeRepository.findAllByEmailIgnoreCase("manager@example.com")).thenReturn(List.of(manager));
		Employee subject = new Employee();
		subject.setId(20L);
		subject.setPositionJobTitle("Officer");
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(subject));
		when(employeeRepository.findById(40L)).thenReturn(Optional.of(manager));
		when(employeeRepository.findDesignationNameByEmployeeId(20L)).thenReturn(Optional.of("Officer"));
		when(routingService.getInitialAuthority(subject)).thenReturn(manager);
		when(routingService.getApprovalChain(subject)).thenReturn(List.of(manager));

		java.security.Principal principal = () -> "MANAGER01";
		goal.setSelfRatingScaleId(null);
		ExtendedModelMap model = new ExtendedModelMap();
		controller.viewGoalSheet(1L, model, principal);

		assertEquals(java.util.Set.of(), model.getAttribute("canRateGoalIds"));
		goal.setSelfRatingScaleId(6L);
		model = new ExtendedModelMap();
		controller.viewGoalSheet(1L, model, principal);
		assertTrue(((java.util.Set<?>) model.getAttribute("canRateGoalIds")).contains(2L));
		assertEquals(Boolean.FALSE, model.getAttribute("canApproveAppraisalStep"));
		controller.rateGoal(1L, 2L, 5L, principal, new RedirectAttributesModelMap());
		verify(goalService).updateGoalRating(1L, 2L, 5L, "MANAGER01");

		goal.setRatingScaleId(5L);
		model = new ExtendedModelMap();
		controller.viewGoalSheet(1L, model, principal);
		assertEquals(Boolean.TRUE, model.getAttribute("isCurrentAppraisalApprover"));
		assertEquals(Boolean.FALSE, model.getAttribute("canApproveAppraisalStep"));

		when(goalService.hasSubmittedAppraiserRating(2L, "MANAGER01")).thenReturn(true);
		model = new ExtendedModelMap();
		controller.viewGoalSheet(1L, model, principal);

		assertEquals(java.util.Set.of(), model.getAttribute("canRateGoalIds"));
		assertEquals(Boolean.TRUE, model.getAttribute("isCurrentAppraisalApprover"));
		assertEquals(Boolean.TRUE, model.getAttribute("canApproveAppraisalStep"));
		assertEquals("redirect:/goal-sheets/view/1", controller.approveAppraisalStep(
				1L, "Reviewed", principal, new RedirectAttributesModelMap()));
		verify(goalService).submitGoalSheetForAppraisal(1L);
		verify(goalSheetService).approveAppraisalStep(1L, "Reviewed", "MANAGER01");
	}

	@Test
	void onlyBoardCanFinalizeCeoAppraisal() {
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
				mock(EmployeeService.class),
				employeeRepository,
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));

		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(1L);
		sheet.setEmployeeId(20L);
		sheet.setTemplateCode("STANDARD");
		sheet.setStatus(ApplicationStatus.IN_PROGRESS);
		GoalDTO goal = rateableGoal(2L, 1L, 30L);
		goal.setRatingScaleId(5L);
		when(goalSheetService.getGoalSheetById(1L)).thenReturn(sheet);
		when(goalService.getByGoalSheetId(1L)).thenReturn(List.of(goal));
		Employee ceo = new Employee();
		ceo.setId(20L);
		ceo.setPositionJobTitle("Chief Executive Officer");
		when(employeeRepository.findById(20L)).thenReturn(Optional.of(ceo));
		when(userRepository.findByUsername("BOARD01")).thenReturn(Optional.of(userWithRole("BOARD")));
		when(userRepository.findByUsername("CEO01")).thenReturn(Optional.of(userWithRole("CEO")));

		ResponseStatusException denied = assertThrows(ResponseStatusException.class,
				() -> controller.approveAppraisalStep(
						1L, null, () -> "CEO01", new RedirectAttributesModelMap()));
		assertEquals(403, denied.getStatusCode().value());
		assertEquals("redirect:/goal-sheets/view/1", controller.approveAppraisalStep(
				1L, "Approved", () -> "BOARD01", new RedirectAttributesModelMap()));
		verify(goalSheetService).approveAppraisalStep(1L, "Approved", "BOARD01");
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
				mock(EmployeeService.class),
				employeeRepository,
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));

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
				mock(EmployeeService.class),
				mock(EmployeeRepository.class),
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));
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
				mock(EmployeeService.class),
				employeeRepository,
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));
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
		goal.setSelfRatingScaleId(5L);
		goal.setEmployeeCompletionSavedAt(LocalDateTime.now());
		return goal;
	}

	private PerformanceCycleRepository ratingOpenCycleRepository(Long cycleId) {
		return ratingCycleRepository(cycleId, AppraisalCycleType.ANNUAL, PerformanceCycleStatus.APPRAISAL_OPEN);
	}

	private PerformanceCycleRepository ratingCycleRepository(Long cycleId, AppraisalCycleType type,
			PerformanceCycleStatus status) {
		PerformanceCycleRepository repository = mock(PerformanceCycleRepository.class);
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setId(cycleId);
		cycle.setCycleType(type);
		cycle.setStatus(status);
		cycle.setActive(true);
		cycle.setAppraisalPeriods(currentAppraisalPeriods(type,
				status == PerformanceCycleStatus.APPRAISAL_OPEN
						|| status == PerformanceCycleStatus.MID_YEAR_REVIEW));
		when(repository.findById(cycleId)).thenReturn(Optional.of(cycle));
		return repository;
	}

	private List<PerformanceCycleAppraisalPeriod> currentAppraisalPeriods(AppraisalCycleType type, boolean open) {
		int count = switch (type) {
			case QUARTERLY, MID_YEAR -> 1;
			case ANNUAL -> 1;
			case MONTHLY -> 0;
		};
		LocalDate today = LocalDate.now();
		LocalDate start = open ? today.minusDays(1) : today.minusDays(10);
		LocalDate end = open ? today.plusDays(1) : today.minusDays(5);
		List<PerformanceCycleAppraisalPeriod> periods = new java.util.ArrayList<>();
		for (int index = 0; index < count; index++) {
			PerformanceCycleAppraisalPeriod period = new PerformanceCycleAppraisalPeriod();
			period.setStartDate(start);
			period.setEndDate(end);
			periods.add(period);
		}
		return periods;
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
				employeeService,
				employeeRepository,
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				mock(ExecutiveGoalSheetSetterService.class));
	}

	private GoalSheetController createFormController(GoalSheetService goalSheetService, GoalService goalService,
			EmployeeService employeeService, EmployeeRepository employeeRepository, UserRepository userRepository,
			GoalSheetPermissionService permissionService) {
		return createFormController(goalSheetService, goalService, employeeService, employeeRepository, userRepository,
				permissionService, mock(ExecutiveGoalSheetSetterService.class));
	}

	private GoalSheetController createFormController(GoalSheetService goalSheetService, GoalService goalService,
			EmployeeService employeeService, EmployeeRepository employeeRepository, UserRepository userRepository,
			GoalSheetPermissionService permissionService, ExecutiveGoalSheetSetterService setterService) {
		return new GoalSheetController(
				goalSheetService,
				mock(GoalSheetExportService.class),
				goalService,
				permissionService,
				mock(PerformanceCycleRepository.class),
				mock(RatingScaleRepository.class),
				employeeService,
				employeeRepository,
				mock(GoalRepository.class),
				userRepository,
				mock(GoalSheetApprovalRoutingService.class),
				setterService);
	}

	private EmployeeDTO employeeDto(Long id, String branchCode, String branch) {
		EmployeeDTO employee = new EmployeeDTO();
		employee.setId(id);
		employee.setBranchCode(branchCode);
		employee.setBranch(branch);
		employee.setDesignationCode("OFFICER");
		return employee;
	}

	private EmployeeDTO executiveEmployeeDto(Long id, String designationCode, String designationName,
			String branchCode, String branch) {
		EmployeeDTO employee = employeeDto(id, branchCode, branch);
		employee.setDesignationCode(designationCode);
		employee.setDesignationName(designationName);
		employee.setPositionJobTitle(designationName);
		return employee;
	}

	private Employee employeeEntity(Long id, String designationCode, String position,
			String branchCode, String branch, String reportToCode, String reportToPosition) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setEmployeeCode("EMP-" + id);
		employee.setDesignationCode(designationCode);
		employee.setPositionJobTitle(position);
		employee.setBranchCode(branchCode);
		employee.setBranch(branch);
		employee.setDepartmentCode("D1");
		employee.setReportToPositionCode(reportToCode);
		employee.setReportToPosition(reportToPosition);
		return employee;
	}

	private User userWithRole(String roleName) {
		User user = new User();
		Role role = new Role();
		role.setRoleName(roleName);
		user.addRole(role);
		return user;
	}
}
