package com.pms.system.feedback.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.dto.Feedback360ReportDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Feedback;
import com.pms.system.pms.entity.FeedbackAnswer;
import com.pms.system.pms.entity.FeedbackCycle;
import com.pms.system.pms.entity.FeedbackQuestion;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.FeedbackRequestQuestion;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.repository.FeedbackAnswerRepository;
import com.pms.system.pms.repository.FeedbackCycleRepository;
import com.pms.system.pms.repository.FeedbackQuestionRepository;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestQuestionRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.RatingScaleRepository;

class Feedback360ReportServiceTest {

	@Test
	void reportsEveryEvaluatorSeparatelyAndComputesEachSubmissionMetrics() {
		FeedbackRequestRepository requestRepository = mock(FeedbackRequestRepository.class);
		FeedbackRepository feedbackRepository = mock(FeedbackRepository.class);
		FeedbackAnswerRepository answerRepository = mock(FeedbackAnswerRepository.class);
		FeedbackQuestionRepository questionRepository = mock(FeedbackQuestionRepository.class);
		FeedbackRequestQuestionRepository requestQuestionRepository = mock(FeedbackRequestQuestionRepository.class);
		FeedbackCycleRepository cycleRepository = mock(FeedbackCycleRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		RatingScaleRepository ratingScaleRepository = mock(RatingScaleRepository.class);
		Feedback360ReportService service = new Feedback360ReportService(requestRepository, feedbackRepository,
				answerRepository, questionRepository, requestQuestionRepository, cycleRepository, employeeRepository,
				ratingScaleRepository);

		FeedbackRequest selected = request(100L, 1L);
		FeedbackRequest other = request(200L, 2L);
		when(requestRepository.findById(100L)).thenReturn(Optional.of(selected));
		when(requestRepository.findByContextTypeAndContextIdAndFeedbackType("FEEDBACK_CYCLE", 50L, "360"))
				.thenReturn(List.of(selected, other));
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(100L))
				.thenReturn(List.of(question(10L, "Selected appraisee question")));
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(200L))
				.thenReturn(List.of(question(20L, "Other appraisee question")));

		Feedback firstResponse = response(501L, 11L, 1L);
		Feedback secondResponse = response(502L, 12L, 1L);
		Feedback selfResponse = response(503L, 1L, 1L);
		selfResponse.setFeedbackSource("SELF");
		when(feedbackRepository.findByFeedbackRequestId(100L))
				.thenReturn(List.of(firstResponse, secondResponse, selfResponse));
		when(feedbackRepository.findByFeedbackRequestId(200L)).thenReturn(List.of());
		when(answerRepository.findByFeedbackIdIn(List.of(501L))).thenReturn(
				List.of(answer(firstResponse, 10L, "2.30", null)));
		when(answerRepository.findByFeedbackIdIn(List.of(502L))).thenReturn(
				List.of(answer(secondResponse, 10L, "2.40", null)));
		when(answerRepository.findByFeedbackIdIn(List.of(503L))).thenReturn(
				List.of(answer(selfResponse, 10L, "2.50", "I meet the objective consistently.")));

		FeedbackCycle cycle = new FeedbackCycle();
		cycle.setId(50L);
		cycle.setCycleName("Annual 360");
		cycle.setCycleYear(2026);
		when(cycleRepository.findById(50L)).thenReturn(Optional.of(cycle));
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc())
				.thenReturn(List.of(ratingScale(1), ratingScale(5)));
		Employee employee = employee(1L, "Selected appraisee");
		Employee otherEmployee = employee(2L, "Other appraisee");
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(employee));
		when(employeeRepository.findById(2L)).thenReturn(Optional.of(otherEmployee));

		Feedback360ReportDTO report = service.getReport(100L);

		assertEquals(List.of("Other appraisee", "Selected appraisee"), report.getAppraisees().stream()
				.map(Feedback360ReportDTO.AppraiseeResult::getEmployeeName).toList());
		Feedback360ReportDTO.AppraiseeResult result = report.getAppraisees().get(1);
		assertEquals(2, result.getEvaluatorScores().size());
		assertEquals("Evaluator 1", result.getEvaluatorScores().get(0).getLabel());
		assertEquals(new BigDecimal("2.30"), result.getEvaluatorScores().get(0).getQuestionScores().get(0).getScore());
		assertEquals(new BigDecimal("2.40"), result.getEvaluatorScores().get(1).getQuestionScores().get(0).getScore());
		assertEquals(new BigDecimal("46.00"), result.getEvaluatorScores().get(0).getPercentageScore());
		assertEquals(new BigDecimal("2.50"), result.getSelfTotalScore());
		assertEquals(new BigDecimal("2.50"), result.getSelfAverageScore());
		assertEquals(new BigDecimal("50.00"), result.getSelfPercentageScore());
		assertEquals("I meet the objective consistently.", result.getSelfQuestionScores().get(0).getComment());
		assertNull(result.getEvaluatorScores().get(0).getQuestionScores().get(0).getComment());
	}

	private Feedback response(Long id, Long reviewerId, Long employeeId) {
		Feedback response = new Feedback();
		response.setId(id);
		response.setReviewerId(reviewerId);
		response.setEmployeeId(employeeId);
		response.setFeedbackSource("360");
		return response;
	}

	private FeedbackAnswer answer(Feedback response, Long questionId, String score, String comment) {
		FeedbackQuestion question = new FeedbackQuestion();
		question.setId(questionId);
		FeedbackAnswer answer = new FeedbackAnswer();
		answer.setFeedback(response);
		answer.setQuestion(question);
		answer.setAnswerChoice("MANUAL");
		answer.setScore(new BigDecimal(score));
		answer.setComment(comment);
		return answer;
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

	private RatingScale ratingScale(double value) {
		RatingScale scale = new RatingScale();
		scale.setRatingValue(value);
		return scale;
	}

	private Employee employee(Long id, String name) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setEmployeeName(name);
		return employee;
	}
}
