package com.pms.system.feedback.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.dto.FeedbackQuestionDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.FeedbackQuestion;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.FeedbackRequestQuestion;
import com.pms.system.pms.repository.FeedbackAnswerRepository;
import com.pms.system.pms.repository.FeedbackQuestionRepository;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestQuestionRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;

@ExtendWith(MockitoExtension.class)
class FeedbackQuestionServiceTest {

	@Mock private FeedbackQuestionRepository questionRepository;
	@Mock private FeedbackAnswerRepository answerRepository;
	@Mock private FeedbackRequestQuestionRepository requestQuestionRepository;
	@Mock private FeedbackRequestRepository feedbackRequestRepository;
	@Mock private FeedbackRepository feedbackRepository;
	@Mock private EmployeeRepository employeeRepository;

	@Test
	void snapshotsActiveQuestionsForAnAssignmentAndReusesThatVersion() {
		FeedbackQuestion question = new FeedbackQuestion();
		question.setId(7L);
		question.setQuestionText("Provides clear direction");
		question.setCategory("Leadership");
		question.setAppraiseeRole("CEO");
		question.setDisplayOrder(2);
		FeedbackRequest request = new FeedbackRequest();
		request.setId(41L);
		request.setEmployeeId(11L);
		Employee ceo = employee("Chief Executive Officer");
		FeedbackRequestQuestion snapshot = new FeedbackRequestQuestion();
		snapshot.setFeedbackRequestId(41L);
		snapshot.setQuestionId(7L);
		snapshot.setQuestionText("Provides clear direction");
		snapshot.setCategory("Leadership");
		snapshot.setDisplayOrder(2);

		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(41L))
				.thenReturn(List.of(), List.of(snapshot));
		when(feedbackRequestRepository.findById(41L)).thenReturn(Optional.of(request));
		when(employeeRepository.findById(11L)).thenReturn(Optional.of(ceo));
		when(questionRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc()).thenReturn(List.of(question));
		when(requestQuestionRepository.saveAll(
				org.mockito.ArgumentMatchers.<FeedbackRequestQuestion>anyList()))
				.thenAnswer(invocation -> invocation.getArgument(0));

		FeedbackQuestionService service = new FeedbackQuestionService(questionRepository, answerRepository,
				requestQuestionRepository, feedbackRequestRepository, feedbackRepository, employeeRepository);

		assertEquals("Provides clear direction", service.getQuestionsForRequest(41L).get(0).getQuestionText());
		question.setQuestionText("Changed in the question bank");
		assertEquals("Provides clear direction", service.getQuestionsForRequest(41L).get(0).getQuestionText());
		verify(questionRepository).findByActiveTrueOrderByDisplayOrderAscIdAsc();
	}

	@Test
	void snapshotsQuestionsByGroupAndIncludesSharedQuestionsInBothGroups() {
		FeedbackRequest groupARequest = request(41L, 11L);
		FeedbackRequest groupBRequest = request(42L, 12L);
		FeedbackQuestion groupAQuestion = question(1L, "Sets organizational direction", "GROUP_A");
		FeedbackQuestion groupBQuestion = question(2L, "Supports the branch team", "GROUP_B");
		FeedbackQuestion sharedQuestion = question(3L, "Acts with integrity", "SHARED");
		FeedbackQuestion legacyDirectorQuestion = question(4L, "Guides the directorate", "DIRECTOR");
		when(employeeRepository.findById(11L)).thenReturn(Optional.of(employee("Director")));
		when(employeeRepository.findById(12L)).thenReturn(Optional.of(employee("Chief Financial Officer")));
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(41L)).thenReturn(List.of());
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(42L)).thenReturn(List.of());
		when(questionRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc())
				.thenReturn(List.of(groupAQuestion, groupBQuestion, sharedQuestion, legacyDirectorQuestion));
		when(requestQuestionRepository.saveAll(
				org.mockito.ArgumentMatchers.<FeedbackRequestQuestion>anyList()))
				.thenAnswer(invocation -> invocation.getArgument(0));

		FeedbackQuestionService service = new FeedbackQuestionService(questionRepository, answerRepository,
				requestQuestionRepository, feedbackRequestRepository, feedbackRepository, employeeRepository);
		service.snapshotQuestionsForRequests(List.of(groupARequest, groupBRequest));

		org.mockito.ArgumentCaptor<List<FeedbackRequestQuestion>> snapshots =
				org.mockito.ArgumentCaptor.forClass(List.class);
		verify(requestQuestionRepository, org.mockito.Mockito.times(2)).saveAll(snapshots.capture());
		assertEquals(List.of(1L, 3L, 4L), snapshots.getAllValues().get(0).stream()
				.map(FeedbackRequestQuestion::getQuestionId).toList());
		assertEquals(List.of(2L, 3L), snapshots.getAllValues().get(1).stream()
				.map(FeedbackRequestQuestion::getQuestionId).toList());
	}

	@Test
	void blocksSnapshotWhenAnAppraiseeRoleHasNoActiveQuestions() {
		FeedbackRequest request = request(41L, 11L);
		FeedbackQuestion groupBQuestion = question(2L, "Supports the branch team", "GROUP_B");
		when(employeeRepository.findById(11L)).thenReturn(Optional.of(employee("CEO")));
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(41L)).thenReturn(List.of());
		when(questionRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc()).thenReturn(List.of(groupBQuestion));

		FeedbackQuestionService service = new FeedbackQuestionService(questionRepository, answerRepository,
				requestQuestionRepository, feedbackRequestRepository, feedbackRepository, employeeRepository);

		org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
				() -> service.snapshotQuestionsForRequests(List.of(request)));
		org.mockito.Mockito.verify(requestQuestionRepository, org.mockito.Mockito.never())
				.saveAll(org.mockito.ArgumentMatchers.<FeedbackRequestQuestion>anyList());
	}

	@Test
	void includesSharedQuestionsInEveryRoleQuestionnaire() {
		FeedbackQuestion sharedQuestion = question(3L, "Acts with integrity", "SHARED");
		FeedbackQuestion branchManagerQuestion = question(4L, "Supports the branch team", "BRANCH_MANAGER");
		when(employeeRepository.findById(13L)).thenReturn(Optional.of(employee("Branch Manager")));
		when(questionRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc())
				.thenReturn(List.of(sharedQuestion, branchManagerQuestion));
		when(requestQuestionRepository.saveAll(
				org.mockito.ArgumentMatchers.<FeedbackRequestQuestion>anyList()))
				.thenAnswer(invocation -> invocation.getArgument(0));
		FeedbackRequest request = request(43L, 13L);
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(43L)).thenReturn(List.of());

		FeedbackQuestionService service = new FeedbackQuestionService(questionRepository, answerRepository,
				requestQuestionRepository, feedbackRequestRepository, feedbackRepository, employeeRepository);
		service.snapshotQuestionsForRequests(List.of(request));

		org.mockito.ArgumentCaptor<List<FeedbackRequestQuestion>> snapshots =
				org.mockito.ArgumentCaptor.forClass(List.class);
		verify(requestQuestionRepository).saveAll(snapshots.capture());
		assertEquals(List.of(3L, 4L), snapshots.getValue().stream()
				.map(FeedbackRequestQuestion::getQuestionId).toList());
	}

	@Test
	void savesOnlyGroupSelectionsRatherThanDesignationSelections() {
		FeedbackQuestionService service = new FeedbackQuestionService(questionRepository, answerRepository,
				requestQuestionRepository, feedbackRequestRepository, feedbackRepository, employeeRepository);
		FeedbackQuestionDTO groupA = new FeedbackQuestionDTO();
		groupA.setQuestionText("Guides the organization");
		groupA.setAppraiseeRole("GROUP_A");
		groupA.setCategory("Leadership");
		service.saveQuestion(groupA);

		org.mockito.ArgumentCaptor<FeedbackQuestion> savedQuestion =
				org.mockito.ArgumentCaptor.forClass(FeedbackQuestion.class);
		verify(questionRepository).save(savedQuestion.capture());
		assertEquals("GROUP_A", savedQuestion.getValue().getAppraiseeRole());
		assertEquals("Leadership", savedQuestion.getValue().getCategory());

		FeedbackQuestionDTO designationSpecific = new FeedbackQuestionDTO();
		designationSpecific.setQuestionText("Guides a directorate");
		designationSpecific.setAppraiseeRole("DIRECTOR");
		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
				() -> service.saveQuestion(designationSpecific));
	}

	@Test
	void rejectsCategoriesOutsideTheFour360Options() {
		FeedbackQuestionService service = new FeedbackQuestionService(questionRepository, answerRepository,
				requestQuestionRepository, feedbackRequestRepository, feedbackRepository, employeeRepository);
		FeedbackQuestionDTO question = new FeedbackQuestionDTO();
		question.setQuestionText("Uses the correct category");
		question.setAppraiseeRole("SHARED");
		question.setCategory("Communication");

		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
				() -> service.saveQuestion(question));
	}

	private FeedbackRequest request(Long id, Long employeeId) {
		FeedbackRequest request = new FeedbackRequest();
		request.setId(id);
		request.setEmployeeId(employeeId);
		return request;
	}

	private FeedbackQuestion question(Long id, String text, String appraiseeRole) {
		FeedbackQuestion question = new FeedbackQuestion();
		question.setId(id);
		question.setQuestionText(text);
		question.setAppraiseeRole(appraiseeRole);
		question.setDisplayOrder(id.intValue());
		return question;
	}

	private Employee employee(String designationName) {
		Employee employee = new Employee();
		employee.setPositionJobTitle(designationName);
		return employee;
	}
}
