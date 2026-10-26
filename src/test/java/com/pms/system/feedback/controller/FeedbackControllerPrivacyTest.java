package com.pms.system.feedback.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.security.Principal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.ui.ExtendedModelMap;

import com.pms.system.feedback.service.FeedbackService;
import com.pms.system.feedback.service.FeedbackQuestionService;
import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.pms.dto.FeedbackDTO;
import com.pms.system.pms.dto.FeedbackQuestionDTO;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.FeedbackRequestReviewer;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.FeedbackRequestReviewerRepository;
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

	private FeedbackController controller;

	@BeforeEach
	void setUp() {
		controller = new FeedbackController(feedbackService, feedbackQuestionService, userRepository, employeeRepository,
				feedbackRequestService, feedbackRequestRepository, reviewerRepository, feedbackRepository);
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
		when(employeeRepository.findByEmailIgnoreCase("employee@example.com")).thenReturn(Optional.of(employee));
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
	void assigned360RequestAppearsForReviewerLoggedInWithEmployeeCode() {
		User user = new User();
		user.setEmailAddress("reviewer@example.com");
		Employee reviewer = new Employee();
		reviewer.setId(7L);
		FeedbackRequest requestEntity = new FeedbackRequest();
		requestEntity.setId(12L);
		FeedbackRequestReviewer assignment = new FeedbackRequestReviewer();
		assignment.setReviewerId(7L);
		assignment.setFeedbackRequest(requestEntity);
		FeedbackRequestDTO request = new FeedbackRequestDTO();
		request.setId(12L);
		request.setStatus("PENDING");
		request.setFeedbackType("360");
		request.setDeadline(null);

		when(userRepository.findByUsername("EMP007")).thenReturn(Optional.of(user));
		when(employeeRepository.findByEmailIgnoreCase("reviewer@example.com")).thenReturn(Optional.empty());
		when(employeeRepository.findByEmployeeCodeIgnoreCase("EMP007")).thenReturn(Optional.of(reviewer));
		when(feedbackService.getByEmployeeId(7L)).thenReturn(List.of());
		when(reviewerRepository.findByReviewerIdWithFeedbackRequest(7L)).thenReturn(List.of(assignment));
		when(feedbackRequestService.getFeedbackRequestById(12L)).thenReturn(request);
		when(feedbackRepository.existsByFeedbackRequestIdAndReviewerId(12L, 7L)).thenReturn(false);

		ExtendedModelMap model = new ExtendedModelMap();
		controller.myFeedback(model, () -> "EMP007");

		@SuppressWarnings("unchecked")
		List<FeedbackRequestDTO> assignedRequests = (List<FeedbackRequestDTO>) model.getAttribute("assignedRequests");
		assertEquals(List.of(request), assignedRequests);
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
		when(employeeRepository.findByEmailIgnoreCase("reviewer@example.com")).thenReturn(Optional.of(reviewer));
		when(reviewerRepository.existsByFeedbackRequestIdAndReviewerId(12L, 7L)).thenReturn(true);
		when(feedbackRequestRepository.findById(12L)).thenReturn(Optional.of(request));
		when(feedbackRepository.existsByFeedbackRequestIdAndReviewerId(12L, 7L)).thenReturn(false);
		when(feedbackQuestionService.getQuestionsForRequest(12L)).thenReturn(List.of(question));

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
