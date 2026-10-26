package com.pms.system.feedback.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.dto.Feedback360ReportDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.FeedbackCycle;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.FeedbackRequestQuestion;
import com.pms.system.pms.repository.FeedbackAnswerRepository;
import com.pms.system.pms.repository.FeedbackCycleRepository;
import com.pms.system.pms.repository.FeedbackQuestionRepository;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestQuestionRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;

class Feedback360ReportServiceTest {

	@Test
	void percentileUsesInclusiveLinearInterpolation() {
		assertEquals(4.1, Feedback360ReportService.percentile(List.of(2.0, 4.0, 6.0, 12.0), 0.35), 0.0001);
		assertEquals(12.0, Feedback360ReportService.percentile(List.of(2.0, 4.0, 6.0, 12.0), 1.0), 0.0);
		assertNull(Feedback360ReportService.percentile(List.of(), 0.5));
	}

	@Test
	void ratingAppliesTheDocumentedStrictPercentileThresholds() {
		assertEquals(1, Feedback360ReportService.rating(13.0, 3.0, 5.0, 8.0, 12.0));
		assertEquals(2, Feedback360ReportService.rating(10.0, 3.0, 5.0, 8.0, 12.0));
		assertEquals(3, Feedback360ReportService.rating(7.0, 3.0, 5.0, 8.0, 12.0));
		assertEquals(4, Feedback360ReportService.rating(4.0, 3.0, 5.0, 8.0, 12.0));
		assertEquals(5, Feedback360ReportService.rating(2.0, 3.0, 5.0, 8.0, 12.0));
		assertNull(Feedback360ReportService.rating(3.0, 3.0, 5.0, 8.0, 12.0));
	}

	@Test
	void reportShowsOnlyTheSelectedAppraisee() {
		FeedbackRequestRepository requestRepository = mock(FeedbackRequestRepository.class);
		FeedbackRepository feedbackRepository = mock(FeedbackRepository.class);
		FeedbackAnswerRepository answerRepository = mock(FeedbackAnswerRepository.class);
		FeedbackQuestionRepository questionRepository = mock(FeedbackQuestionRepository.class);
		FeedbackRequestQuestionRepository requestQuestionRepository = mock(FeedbackRequestQuestionRepository.class);
		FeedbackCycleRepository cycleRepository = mock(FeedbackCycleRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		Feedback360ReportService service = new Feedback360ReportService(requestRepository, feedbackRepository,
				answerRepository, questionRepository, requestQuestionRepository, cycleRepository, employeeRepository);

		FeedbackRequest selected = request(100L, 1L);
		FeedbackRequest other = request(200L, 2L);
		when(requestRepository.findById(100L)).thenReturn(Optional.of(selected));
		when(requestRepository.findByContextTypeAndContextIdAndFeedbackType("FEEDBACK_CYCLE", 50L, "360"))
				.thenReturn(List.of(selected, other));
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(100L))
				.thenReturn(List.of(question(10L, "Selected appraisee question")));
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(200L))
				.thenReturn(List.of(question(20L, "Other appraisee question")));
		when(feedbackRepository.findByFeedbackRequestId(100L)).thenReturn(List.of());
		when(feedbackRepository.findByFeedbackRequestId(200L)).thenReturn(List.of());
		FeedbackCycle cycle = new FeedbackCycle();
		cycle.setId(50L);
		cycle.setCycleName("Annual 360");
		cycle.setCycleYear(2026);
		when(cycleRepository.findById(50L)).thenReturn(Optional.of(cycle));
		Employee employee = new Employee();
		employee.setId(1L);
		employee.setEmployeeName("Selected appraisee");
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(employee));
		when(employeeRepository.findById(2L)).thenReturn(Optional.of(new Employee()));

		Feedback360ReportDTO report = service.getReport(100L);

		assertEquals(1, report.getAppraisees().size());
		assertEquals("Selected appraisee", report.getAppraisees().get(0).getEmployeeName());
	}

	private FeedbackRequest request(Long id, Long employeeId) {
		FeedbackRequest request = new FeedbackRequest();
		request.setId(id);
		request.setEmployeeId(employeeId);
		request.setFeedbackType("360");
		request.setContextType("FEEDBACK_CYCLE");
		request.setContextId(50L);
		return request;
	}

	private FeedbackRequestQuestion question(Long id, String text) {
		FeedbackRequestQuestion question = new FeedbackRequestQuestion();
		question.setQuestionId(id);
		question.setQuestionText(text);
		question.setDisplayOrder(1);
		return question;
	}
}
