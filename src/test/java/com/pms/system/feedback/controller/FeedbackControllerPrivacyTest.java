package com.pms.system.feedback.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.security.Principal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.ArgumentCaptor;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.pms.system.feedback.service.FeedbackService;
import com.pms.system.feedback.service.FeedbackQuestionService;
import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.goal.service.GoalService;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.menu.service.RoleMenuPermissionService;
import com.pms.system.pms.dto.FeedbackDTO;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.dto.FeedbackQuestionDTO;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.FeedbackRequestReviewer;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.FeedbackRequestReviewerRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class FeedbackControllerPrivacyTest {

	@Mock
	private FeedbackService feedbackService;
	@Mock
	private FeedbackQuestionService feedbackQuestionService;
	@Mock
	private UserRepository userRepository;
	@Mock
	private EmployeeRepository employeeRepository;
	@Mock
	private FeedbackRequestService feedbackRequestService;
	@Mock
	private FeedbackRequestRepository feedbackRequestRepository;
	@Mock
	private FeedbackRequestReviewerRepository reviewerRepository;
	@Mock
	private FeedbackRepository feedbackRepository;
	@Mock
	private RatingScaleRepository ratingScaleRepository;
	@Mock
	private GoalSheetService goalSheetService;
	@Mock
	private GoalService goalService;
	@Mock
	private RoleMenuPermissionService roleMenuPermissionService;

	private FeedbackController controller;

	@BeforeEach
	void setUp() {
		controller = new FeedbackController(feedbackService, feedbackQuestionService, userRepository, employeeRepository,
				feedbackRequestService, feedbackRequestRepository, reviewerRepository, feedbackRepository,
				ratingScaleRepository, goalSheetService, goalService, roleMenuPermissionService);
	}

	@Test
	void newFeedbackFormUsesTheSignedInEmployeeAndLoadsGoalOptions() {
		User authorUser = new User();
		authorUser.setEmailAddress("author@example.com");
		Employee author = new Employee();
		author.setId(17L);
		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(31L);
		sheet.setSheetCode("GS-31");
		sheet.setSheetTitle("Annual goals");
		sheet.setEmployeeId(22L);
		GoalDTO goal = new GoalDTO();
		goal.setId(45L);
		goal.setGoalSheetId(31L);
		goal.setGoalTitle("Improve service quality");
		when(userRepository.findByUsername("author")).thenReturn(Optional.of(authorUser));
		when(employeeRepository.findAllByEmailIgnoreCase("author@example.com")).thenReturn(List.of(author));
		when(goalSheetService.getActiveGoalSheets()).thenReturn(List.of(sheet));
		when(goalService.getByGoalSheetId(31L)).thenReturn(List.of(goal));

		ExtendedModelMap model = new ExtendedModelMap();
		controller.showFeedbackForm(model, () -> "author");

		FeedbackDTO form = (FeedbackDTO) model.getAttribute("feedback");
		assertEquals(17L, form.getReviewerId());
		assertEquals("MEDIUM", form.getNotificationPriority());
		assertEquals(false, model.getAttribute("canSelectReviewer"));
		assertEquals(List.of(sheet), model.getAttribute("goalSheets"));
		assertEquals(List.of(goal), model.getAttribute("feedbackGoals"));
	}

	@Test
	void newFeedbackFormSupportsEmployeeCodeLoginWithoutEmailMatch() {
		User user = new User();
		user.setEmailAddress("unmatched@example.com");
		Employee employee = new Employee();
		employee.setId(17L);
		when(userRepository.findByUsername("EMP017")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("unmatched@example.com")).thenReturn(List.of());
		when(employeeRepository.findByEmployeeCodeIgnoreCase("EMP017")).thenReturn(Optional.of(employee));

		ExtendedModelMap model = new ExtendedModelMap();
		controller.showFeedbackForm(model, () -> "EMP017");

		FeedbackDTO form = (FeedbackDTO) model.getAttribute("feedback");
		assertEquals(17L, form.getReviewerId());
		assertEquals(null, model.getAttribute("profileError"));
	}

	@Test
	void newFeedbackFormShowsFriendlyMessageWhenEmployeeProfileIsMissing() {
		User user = new User();
		user.setEmailAddress("admin@example.com");
		when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("admin@example.com")).thenReturn(List.of());
		when(employeeRepository.findByEmployeeCodeIgnoreCase("admin")).thenReturn(Optional.empty());

		ExtendedModelMap model = new ExtendedModelMap();
		controller.showFeedbackForm(model, () -> "admin");

		assertEquals("No employee profile matches your account. Link your account email or use your employee code as the login ID.",
				model.getAttribute("profileError"));
	}

	@Test
	void savingGoalFeedbackUsesSheetEmployeeAndSelectedPriority() {
		User authorUser = new User();
		authorUser.setEmailAddress("author@example.com");
		Employee author = new Employee();
		author.setId(17L);
		GoalSheetDTO sheet = new GoalSheetDTO();
		sheet.setId(31L);
		sheet.setEmployeeId(22L);
		sheet.setActive(true);
		GoalDTO goal = new GoalDTO();
		goal.setId(45L);
		goal.setGoalSheetId(31L);
		goal.setGoalTitle("Improve service quality");
		when(userRepository.findByUsername("author")).thenReturn(Optional.of(authorUser));
		when(employeeRepository.findAllByEmailIgnoreCase("author@example.com")).thenReturn(List.of(author));
		when(goalSheetService.getGoalSheetById(31L)).thenReturn(sheet);
		when(goalService.getByGoalSheetId(31L)).thenReturn(List.of(goal));
		FeedbackDTO submitted = new FeedbackDTO();
		submitted.setFeedbackCode("FB-TEST-1");
		submitted.setGoalSheetId(31L);
		submitted.setGoalId(45L);
		submitted.setNotificationPriority("HIGH");
		BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(submitted, "feedback");

		String result = controller.saveFeedback(submitted, bindingResult, new ExtendedModelMap(),
				new RedirectAttributesModelMap(), () -> "author");

		assertEquals("redirect:/feedback/all", result);
		ArgumentCaptor<FeedbackDTO> feedbackCaptor = ArgumentCaptor.forClass(FeedbackDTO.class);
		verify(feedbackService).createFeedback(feedbackCaptor.capture());
		assertEquals(17L, feedbackCaptor.getValue().getReviewerId());
		assertEquals(22L, feedbackCaptor.getValue().getEmployeeId());
		assertEquals(31L, feedbackCaptor.getValue().getGoalSheetId());
		assertEquals(45L, feedbackCaptor.getValue().getGoalId());
		assertEquals("Improve service quality", feedbackCaptor.getValue().getGoalTitle());
		assertEquals("HIGH", feedbackCaptor.getValue().getNotificationPriority());
		assertEquals("GOAL_SHEET", feedbackCaptor.getValue().getFeedbackSource());
		assertEquals("CONSTRUCTIVE", feedbackCaptor.getValue().getFeedbackType());
		assertEquals(null, feedbackCaptor.getValue().getRating());
	}

	@Test
	void employeeCannotSeeIndividual360ResponsesOnMyFeedbackPage() {
		User user = new User();
		user.setEmailAddress("employee@example.com");
		Employee employee = new Employee();
		employee.setId(7L);
		FeedbackDTO confidential = new FeedbackDTO();
		confidential.setFeedbackType("360");
		confidential.setFeedbackSource("360");
		confidential.setRating(5.0);
		FeedbackDTO ordinaryFeedback = new FeedbackDTO();
		ordinaryFeedback.setFeedbackType("Constructive");
		ordinaryFeedback.setFeedbackSource("Peer");

		when(userRepository.findByUsername("employee")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("employee@example.com")).thenReturn(List.of(employee));
		when(feedbackService.getByEmployeeId(7L)).thenReturn(List.of(confidential, ordinaryFeedback));
		when(reviewerRepository.findByReviewerIdWithFeedbackRequest(7L)).thenReturn(List.of());

		ExtendedModelMap model = new ExtendedModelMap();
		Principal principal = () -> "employee";
		controller.myFeedback(model, principal);

		@SuppressWarnings("unchecked")
		List<FeedbackDTO> visibleFeedback = (List<FeedbackDTO>) model.getAttribute("feedbackList");
		assertEquals(List.of(ordinaryFeedback), visibleFeedback);
	}

	@Test
	void myFeedbackResolvesEmployeeCodeWhenAccountEmailIsDuplicated() {
		User user = new User();
		user.setEmailAddress("shared@example.com");
		Employee employee = new Employee();
		employee.setId(7L);
		when(userRepository.findByUsername("EMP007")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("shared@example.com"))
				.thenReturn(List.of(new Employee(), new Employee()));
		when(employeeRepository.findByEmployeeCodeIgnoreCase("EMP007")).thenReturn(Optional.of(employee));
		when(feedbackService.getByEmployeeId(7L)).thenReturn(List.of());
		when(reviewerRepository.findByReviewerIdWithFeedbackRequest(7L)).thenReturn(List.of());

		ExtendedModelMap model = new ExtendedModelMap();
		controller.myFeedback(model, () -> "EMP007");

		assertEquals(null, model.getAttribute("privacyError"));
		verify(employeeRepository, never()).findByEmailIgnoreCase("shared@example.com");
	}

	@Test
	void assigned360RequestsAppearBeforeAndAfterCycleOpensForReviewerLoggedInWithEmployeeCode() {
		User user = new User();
		user.setEmailAddress("reviewer@example.com");
		Employee reviewer = new Employee();
		reviewer.setId(7L);
		FeedbackRequest requestEntity = new FeedbackRequest();
		requestEntity.setId(12L);
		FeedbackRequestReviewer assignment = new FeedbackRequestReviewer();
		assignment.setReviewerId(7L);
		assignment.setFeedbackRequest(requestEntity);
		FeedbackRequest preOpenRequestEntity = new FeedbackRequest();
		preOpenRequestEntity.setId(13L);
		FeedbackRequestReviewer preOpenAssignment = new FeedbackRequestReviewer();
		preOpenAssignment.setReviewerId(7L);
		preOpenAssignment.setFeedbackRequest(preOpenRequestEntity);
		FeedbackRequestDTO openRequest = new FeedbackRequestDTO();
		openRequest.setId(12L);
		openRequest.setStatus("PENDING");
		openRequest.setFeedbackType("360");
		FeedbackRequestDTO preOpenRequest = new FeedbackRequestDTO();
		preOpenRequest.setId(13L);
		preOpenRequest.setStatus("NOMINATIONS");
		preOpenRequest.setFeedbackType("360");

		when(userRepository.findByUsername("EMP007")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("reviewer@example.com")).thenReturn(List.of());
		when(employeeRepository.findByEmployeeCodeIgnoreCase("EMP007")).thenReturn(Optional.of(reviewer));
		when(feedbackService.getByEmployeeId(7L)).thenReturn(List.of());
		when(reviewerRepository.findByReviewerIdWithFeedbackRequest(7L))
				.thenReturn(List.of(assignment, preOpenAssignment));
		when(feedbackRequestService.getFeedbackRequestById(12L)).thenReturn(openRequest);
		when(feedbackRequestService.getFeedbackRequestById(13L)).thenReturn(preOpenRequest);
		when(feedbackRepository.existsByFeedbackRequestIdAndReviewerId(12L, 7L)).thenReturn(false);
		when(feedbackRepository.existsByFeedbackRequestIdAndReviewerId(13L, 7L)).thenReturn(false);

		ExtendedModelMap model = new ExtendedModelMap();
		controller.myFeedback(model, () -> "EMP007");

		@SuppressWarnings("unchecked")
		List<FeedbackRequestDTO> assignedRequests = (List<FeedbackRequestDTO>) model.getAttribute("assignedRequests");
		assertEquals(List.of(openRequest, preOpenRequest), assignedRequests);
	}

	@Test
	void nonHrAdministratorCannotSeeIndividual360ResponsesInFeedbackAdministrationList() {
		FeedbackDTO confidential = new FeedbackDTO();
		confidential.setFeedbackType("360");
		confidential.setFeedbackSource("360");
		FeedbackDTO ordinaryFeedback = new FeedbackDTO();
		ordinaryFeedback.setFeedbackType("Constructive");
		ordinaryFeedback.setFeedbackSource("Peer");
		when(feedbackService.getAllFeedback()).thenReturn(List.of(confidential, ordinaryFeedback));
		var admin = new UsernamePasswordAuthenticationToken("employee", "password",
				List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));

		ExtendedModelMap model = new ExtendedModelMap();
		controller.showAllFeedback(model, admin);

		@SuppressWarnings("unchecked")
		List<FeedbackDTO> visibleFeedback = (List<FeedbackDTO>) model.getAttribute("feedbackList");
		assertEquals(List.of(ordinaryFeedback), visibleFeedback);
	}

	@Test
	void hrAdministratorDoesNotSee360ResponsesInRegularFeedbackManagement() {
		FeedbackDTO confidential = new FeedbackDTO();
		confidential.setFeedbackType("360");
		confidential.setFeedbackSource("360");
		FeedbackDTO ordinaryFeedback = new FeedbackDTO();
		ordinaryFeedback.setFeedbackType("Constructive");
		ordinaryFeedback.setFeedbackSource("Peer");
		when(feedbackService.getAllFeedback()).thenReturn(List.of(confidential, ordinaryFeedback));
		var hrAdministrator = new UsernamePasswordAuthenticationToken("hr", "password",
				List.of(new SimpleGrantedAuthority("ROLE_HR_ADMIN")));

		ExtendedModelMap model = new ExtendedModelMap();
		controller.showAllFeedback(model, hrAdministrator);

		@SuppressWarnings("unchecked")
		List<FeedbackDTO> visibleFeedback = (List<FeedbackDTO>) model.getAttribute("feedbackList");
		assertEquals(List.of(ordinaryFeedback), visibleFeedback);
	}

	@Test
	void nonHrCannotFetch360ResponsesThroughEmployeeApi() {
		FeedbackDTO confidential = new FeedbackDTO();
		confidential.setFeedbackType("360");
		confidential.setFeedbackSource("360");
		FeedbackDTO ordinaryFeedback = new FeedbackDTO();
		ordinaryFeedback.setFeedbackType("Constructive");
		when(feedbackService.getByEmployeeId(7L)).thenReturn(List.of(confidential, ordinaryFeedback));

		var response = controller.getByEmployeeId(7L, () -> "employee");

		assertEquals(List.of(ordinaryFeedback), response.getBody());
	}

	@Test
	void roleMenuViewPermissionAllowsConfidential360ApiResponses() {
		FeedbackDTO confidential = new FeedbackDTO();
		confidential.setFeedbackType("360");
		confidential.setFeedbackSource("360");
		when(feedbackService.getByEmployeeId(7L)).thenReturn(List.of(confidential));
		when(roleMenuPermissionService.hasPermission("feedback-manager", "/feedback/all", "VIEW"))
				.thenReturn(true);

		var response = controller.getByEmployeeId(7L, () -> "feedback-manager");

		assertEquals(List.of(confidential), response.getBody());
	}

	@Test
	void assigned360ResponseRendersConfiguredQuestions() {
		User user = new User();
		user.setEmailAddress("reviewer@example.com");
		Employee reviewer = new Employee();
		reviewer.setId(7L);
		reviewer.setEmployeeName("Reviewer");
		FeedbackRequest request = new FeedbackRequest();
		request.setId(12L);
		request.setEmployeeId(30L);
		request.setFeedbackType("360");
		request.setStatus("PENDING");
		FeedbackQuestionDTO question = new FeedbackQuestionDTO();
		question.setId(4L);
		question.setQuestionText("Provides clear direction");
		when(userRepository.findByUsername("reviewer")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("reviewer@example.com")).thenReturn(List.of(reviewer));
		when(reviewerRepository.existsByFeedbackRequestIdAndReviewerId(12L, 7L)).thenReturn(true);
		when(feedbackRequestRepository.findById(12L)).thenReturn(Optional.of(request));
		when(feedbackRepository.existsByFeedbackRequestIdAndReviewerId(12L, 7L)).thenReturn(false);
		when(feedbackQuestionService.getQuestionsForRequest(12L, 7L)).thenReturn(List.of(question));

		ExtendedModelMap model = new ExtendedModelMap();
		controller.respondToRequest(12L, model, () -> "reviewer");

		assertEquals(true, model.getAttribute("is360Questionnaire"));
		FeedbackDTO form = (FeedbackDTO) model.getAttribute("feedback");
		assertEquals(true, form.getIsAnonymous(),
				"360 responses must always be anonymous regardless of any submitted form values.");
		assertEquals(4L, form.getQuestionnaireAnswers().get(0).getQuestionId());
		assertEquals("Provides clear direction", form.getQuestionnaireAnswers().get(0).getQuestionText());
	}
}
