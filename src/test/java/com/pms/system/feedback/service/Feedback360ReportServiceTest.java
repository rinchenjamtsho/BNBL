package com.pms.system.feedback.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.dto.Feedback360ReportDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Feedback;
import com.pms.system.pms.entity.FeedbackAnswer;
import com.pms.system.pms.entity.FeedbackCycle;
import com.pms.system.pms.entity.FeedbackQuestion;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.FeedbackRequestReviewer;
import com.pms.system.pms.entity.FeedbackRequestQuestion;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.repository.SystemConfigRepository;
import com.pms.system.pms.repository.FeedbackAnswerRepository;
import com.pms.system.pms.repository.FeedbackCycleRepository;
import com.pms.system.pms.repository.FeedbackQuestionRepository;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestQuestionRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.FeedbackRequestReviewerRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;

class Feedback360ReportServiceTest {

	@Test
	void reportsApprovedReviewerCategoryAveragesWithoutReviewerIdentities() {
		FeedbackRequestRepository requestRepository = mock(FeedbackRequestRepository.class);
		FeedbackRequestReviewerRepository reviewerRepository = mock(FeedbackRequestReviewerRepository.class);
		FeedbackRepository feedbackRepository = mock(FeedbackRepository.class);
		FeedbackAnswerRepository answerRepository = mock(FeedbackAnswerRepository.class);
		FeedbackCycleRepository cycleRepository = mock(FeedbackCycleRepository.class);
		FeedbackCycle cycle = new FeedbackCycle();
		cycle.setId(50L);
		cycle.setCycleName("Annual 360");
		cycle.setCycleYear(2026);
		cycle.setStatus("RESULTS_APPROVED");
		when(cycleRepository.findById(50L)).thenReturn(Optional.of(cycle));
		FeedbackRequest request = request(100L, 1L);
		request.setStatus("COMPLETED");
		when(requestRepository.findByEmployeeIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(request));
		FeedbackRequestReviewer peerAssignment = new FeedbackRequestReviewer();
		peerAssignment.setReviewerId(2L);
		peerAssignment.setReviewerType("PEER");
		FeedbackRequestReviewer supervisorAssignment = new FeedbackRequestReviewer();
		supervisorAssignment.setReviewerId(3L);
		supervisorAssignment.setReviewerType("SUPERVISOR");
		when(reviewerRepository.findByFeedbackRequestId(100L))
				.thenReturn(List.of(peerAssignment, supervisorAssignment));
		Feedback peerResponse = response(501L, 2L, 1L);
		Feedback supervisorResponse = response(502L, 3L, 1L);
		when(feedbackRepository.findByFeedbackRequestId(100L))
				.thenReturn(List.of(peerResponse, supervisorResponse));
		when(answerRepository.findByFeedbackIdIn(Set.of(501L, 502L)))
				.thenReturn(List.of(answer(peerResponse, 10L, "4.00", null),
						answer(supervisorResponse, 10L, "2.00", null)));
		Feedback360ReportService service = new Feedback360ReportService(requestRepository, reviewerRepository,
				feedbackRepository, answerRepository, mock(FeedbackQuestionRepository.class),
				mock(FeedbackRequestQuestionRepository.class), cycleRepository,
				mock(PerformanceCycleRepository.class), mock(EmployeeRepository.class),
				mock(RatingScaleRepository.class), mock(SystemConfigRepository.class));

		var averages = service.getApprovedReviewerCategoryAverages(1L, 2026);

		assertEquals(new BigDecimal("4.00"), averages.get("PEER"));
		assertEquals(new BigDecimal("2.00"), averages.get("SUPERVISOR"));
		assertTrue(averages.keySet().stream().noneMatch(key -> key.matches("\\d+")));
	}

	@Test
	void reportsUseTheLinkedAnnualPerformanceCycle() {
		FeedbackRequestRepository requestRepository = mock(FeedbackRequestRepository.class);
		FeedbackRepository feedbackRepository = mock(FeedbackRepository.class);
		FeedbackQuestionRepository questionRepository = mock(FeedbackQuestionRepository.class);
		FeedbackRequestQuestionRepository requestQuestionRepository = mock(FeedbackRequestQuestionRepository.class);
		FeedbackCycleRepository cycleRepository = mock(FeedbackCycleRepository.class);
		PerformanceCycleRepository performanceCycleRepository = mock(PerformanceCycleRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		RatingScaleRepository ratingScaleRepository = mock(RatingScaleRepository.class);
		FeedbackRequest request = request(100L, 1L);
		request.setContextType("PERFORMANCE_CYCLE");
		request.setContextId(80L);
		when(requestRepository.findById(100L)).thenReturn(Optional.of(request));
		when(requestRepository.findByContextTypeAndContextIdAndFeedbackType("PERFORMANCE_CYCLE", 80L, "360"))
				.thenReturn(List.of(request));
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(100L))
				.thenReturn(List.of(question(10L, "Annual cycle question")));
		when(feedbackRepository.findByFeedbackRequestId(100L)).thenReturn(List.of());
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setId(80L);
		cycle.setCycleName("Annual Performance Cycle");
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(80L)).thenReturn(Optional.of(cycle));
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc())
				.thenReturn(List.of(ratingScale(1), ratingScale(5)));
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(employee(1L, "Appraisee")));

		Feedback360ReportService service = new Feedback360ReportService(requestRepository,
				mock(FeedbackRequestReviewerRepository.class), feedbackRepository,
				mock(FeedbackAnswerRepository.class), questionRepository, requestQuestionRepository, cycleRepository,
				performanceCycleRepository, employeeRepository, ratingScaleRepository,
				mock(SystemConfigRepository.class));

		Feedback360ReportDTO report = service.getDetailedReport(100L);

		assertEquals("Annual Performance Cycle (2026)", report.getCycleName());
		verify(cycleRepository, never()).findById(80L);
	}

	@Test
	void releasesOneResponseAggregatesWithoutExposingIndividualResponses() {
		FeedbackRequestRepository requestRepository = mock(FeedbackRequestRepository.class);
		FeedbackRepository feedbackRepository = mock(FeedbackRepository.class);
		FeedbackAnswerRepository answerRepository = mock(FeedbackAnswerRepository.class);
		FeedbackQuestionRepository questionRepository = mock(FeedbackQuestionRepository.class);
		FeedbackRequestQuestionRepository requestQuestionRepository = mock(FeedbackRequestQuestionRepository.class);
		FeedbackCycleRepository cycleRepository = mock(FeedbackCycleRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		RatingScaleRepository ratingScaleRepository = mock(RatingScaleRepository.class);
		SystemConfigRepository systemConfigRepository = mock(SystemConfigRepository.class);
		Feedback360ReportService service = new Feedback360ReportService(requestRepository,
				mock(FeedbackRequestReviewerRepository.class), feedbackRepository,
				answerRepository, questionRepository, requestQuestionRepository, cycleRepository,
				mock(PerformanceCycleRepository.class), employeeRepository,
				ratingScaleRepository, systemConfigRepository);

		FeedbackRequest selected = request(100L, 1L);
		FeedbackRequest other = request(200L, 2L);
		when(requestRepository.findById(100L)).thenReturn(Optional.of(selected));
		when(requestRepository.findByContextTypeAndContextIdAndFeedbackType("FEEDBACK_CYCLE", 50L, "360"))
				.thenReturn(List.of(selected, other));
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(100L))
				.thenReturn(List.of(question(10L, "Selected appraisee question")));
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(200L))
				.thenReturn(List.of(question(10L, "Selected appraisee question")));

		Feedback firstResponse = response(501L, 11L, 1L);
		Feedback selfResponse = response(503L, 1L, 1L);
		selfResponse.setFeedbackSource("SELF");
		when(feedbackRepository.findByFeedbackRequestId(100L)).thenReturn(List.of(firstResponse, selfResponse));
		when(feedbackRepository.findByFeedbackRequestId(200L)).thenReturn(List.of());
		when(answerRepository.findByFeedbackIdIn(List.of(501L))).thenReturn(
				List.of(answer(firstResponse, 10L, "2.30", null)));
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
		assertEquals(1, result.getResponseCount());
		assertEquals(1, result.getEvaluatorScores().size());
		assertEquals("External evaluator aggregate", result.getEvaluatorScores().get(0).getLabel());
		assertEquals(0, new BigDecimal("2.3")
				.compareTo(result.getEvaluatorScores().get(0).getQuestionScores().get(0).getScore()));
		assertEquals(new BigDecimal("2.30"), result.getEvaluatorScores().get(0).getAverageScore());
		assertEquals(0, result.getSelfResponseCount());
		assertNull(result.getSelfTotalScore());
		assertEquals(List.of(), result.getSelfQuestionScores());
		assertNull(result.getEvaluatorScores().get(0).getQuestionScores().get(0).getComment());
		assertEquals(0, report.getAppraisees().get(0).getResponseCount());
		assertNull(report.getAppraisees().get(0).getEvaluatorScores().get(0).getAverageScore());

		Feedback360ReportDTO detailedReport = service.getDetailedReport(100L);
		Feedback360ReportDTO.AppraiseeResult detailedResult = detailedReport.getAppraisees().get(1);
		assertEquals(1, detailedResult.getEvaluatorScores().size());
		assertEquals("Evaluator 1", detailedResult.getEvaluatorScores().get(0).getLabel());
		assertEquals(new BigDecimal("2.30"),
				detailedResult.getEvaluatorScores().get(0).getQuestionScores().get(0).getScore());
		assertEquals(1, detailedResult.getSelfResponseCount());
		assertEquals(new BigDecimal("2.50"), detailedResult.getSelfQuestionScores().get(0).getScore());
	}

	@Test
	void calculatesApproved360RatingFromExternalResponses() {
		FeedbackRequestRepository requestRepository = mock(FeedbackRequestRepository.class);
		FeedbackRepository feedbackRepository = mock(FeedbackRepository.class);
		FeedbackAnswerRepository answerRepository = mock(FeedbackAnswerRepository.class);
		FeedbackQuestionRepository questionRepository = mock(FeedbackQuestionRepository.class);
		FeedbackRequestQuestionRepository requestQuestionRepository = mock(FeedbackRequestQuestionRepository.class);
		FeedbackCycleRepository cycleRepository = mock(FeedbackCycleRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		RatingScaleRepository ratingScaleRepository = mock(RatingScaleRepository.class);
		SystemConfigRepository systemConfigRepository = mock(SystemConfigRepository.class);
		Feedback360ReportService service = new Feedback360ReportService(requestRepository,
				mock(FeedbackRequestReviewerRepository.class), feedbackRepository,
				answerRepository, questionRepository, requestQuestionRepository, cycleRepository,
				mock(PerformanceCycleRepository.class), employeeRepository,
				ratingScaleRepository, systemConfigRepository);

		FeedbackCycle cycle = new FeedbackCycle();
		cycle.setId(50L);
		cycle.setCycleName("Annual 360");
		cycle.setCycleYear(2026);
		cycle.setStatus("RESULTS_APPROVED");
		FeedbackRequest request = request(100L, 1L);
		request.setStatus("COMPLETED");
		when(cycleRepository.findAllByOrderByCycleYearDescStartDateDesc()).thenReturn(List.of(cycle));
		when(requestRepository.findByContextTypeAndContextIdAndFeedbackType("FEEDBACK_CYCLE", 50L, "360"))
				.thenReturn(List.of(request));
		when(requestRepository.findById(100L)).thenReturn(Optional.of(request));
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(100L))
				.thenReturn(List.of(question(10L, "Performance")));
		Feedback first = response(501L, 11L, 1L);
		when(feedbackRepository.findByFeedbackRequestId(100L)).thenReturn(List.of(first));
		when(answerRepository.findByFeedbackIdIn(List.of(501L)))
				.thenReturn(List.of(answer(first, 10L, "2.30", null)));
		when(cycleRepository.findById(50L)).thenReturn(Optional.of(cycle));
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc())
				.thenReturn(List.of(
						ratingScale(1, 4.5, 5),
						ratingScale(2, 3.5, 4.49),
						ratingScale(3, 2.5, 3.49),
						ratingScale(4, 1.5, 2.49),
						ratingScale(5, 1, 1.49)));
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(employee(1L, "Appraisee")));
		when(systemConfigRepository.findByConfigKey(anyString())).thenReturn(Optional.empty());
		assertEquals(new BigDecimal("4.00"), service.getApprovedRating(1L, 2026));
		var summary = service.getApprovedSummary(100L, 1L);
		assertEquals(true, summary.isCategorySummaryReleased());
		assertEquals(new BigDecimal("4.00"), summary.getFinalScore());
		assertEquals(0, new BigDecimal("2.3")
				.compareTo(summary.getQuestionSummaries().get(0).getAverageScore()));
		assertEquals(new BigDecimal("4"), summary.getQuestionSummaries().get(0).getQuartileRating());
		when(requestRepository.findByEmployeeIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(request));
		var employeeReports = service.getApprovedFinalReportsForEmployee(1L);
		assertEquals(1, employeeReports.size());
		assertEquals(new BigDecimal("4.00"), employeeReports.get(0).finalScore());
		assertEquals(0, new BigDecimal("2.3").compareTo(employeeReports.get(0).questions().get(0).othersAverageScore()));
		assertEquals(new BigDecimal("4"), employeeReports.get(0).questions().get(0).quartileRating());
		assertThrows(IllegalArgumentException.class, () -> service.getApprovedSummary(100L, 2L));

		cycle.setStatus("CLOSED");
		assertThrows(IllegalStateException.class, () -> service.getApprovedRating(1L, 2026));
		assertThrows(IllegalStateException.class, () -> service.getApprovedSummary(100L, 1L));
	}

	@Test
	void matchesExcelPerQuestionPercentileCutoffsForQuartileRatings() {
		FeedbackRequestRepository requestRepository = mock(FeedbackRequestRepository.class);
		FeedbackRepository feedbackRepository = mock(FeedbackRepository.class);
		FeedbackAnswerRepository answerRepository = mock(FeedbackAnswerRepository.class);
		FeedbackQuestionRepository questionRepository = mock(FeedbackQuestionRepository.class);
		FeedbackRequestQuestionRepository requestQuestionRepository = mock(FeedbackRequestQuestionRepository.class);
		FeedbackCycleRepository cycleRepository = mock(FeedbackCycleRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		RatingScaleRepository ratingScaleRepository = mock(RatingScaleRepository.class);
		SystemConfigRepository systemConfigRepository = mock(SystemConfigRepository.class);
		Feedback360ReportService service = new Feedback360ReportService(requestRepository,
				mock(FeedbackRequestReviewerRepository.class), feedbackRepository,
				answerRepository, questionRepository, requestQuestionRepository, cycleRepository,
				mock(PerformanceCycleRepository.class), employeeRepository,
				ratingScaleRepository, systemConfigRepository);

		FeedbackCycle cycle = new FeedbackCycle();
		cycle.setId(50L);
		cycle.setCycleName("Annual 360");
		cycle.setCycleYear(2026);
		cycle.setStatus("RESULTS_APPROVED");
		when(cycleRepository.findAllByOrderByCycleYearDescStartDateDesc()).thenReturn(List.of(cycle));
		when(cycleRepository.findById(50L)).thenReturn(Optional.of(cycle));
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc()).thenReturn(List.of(ratingScale(5)));
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(anyLong()))
				.thenReturn(List.of(question(10L, "Performance")));
		when(systemConfigRepository.findByConfigKey(anyString())).thenReturn(Optional.empty());
		List<FeedbackRequest> requests = List.of(
				request(100L, 1L), request(200L, 2L), request(300L, 3L), request(400L, 4L));
		requests.forEach(request -> {
			request.setStatus("COMPLETED");
			when(requestRepository.findById(request.getId())).thenReturn(Optional.of(request));
			when(employeeRepository.findById(request.getEmployeeId()))
					.thenReturn(Optional.of(employee(request.getEmployeeId(), "Employee " + request.getEmployeeId())));
		});
		when(requestRepository.findByContextTypeAndContextIdAndFeedbackType("FEEDBACK_CYCLE", 50L, "360"))
				.thenReturn(requests);

		String[] scores = {"1", "4", "7", "12"};
		for (int index = 0; index < requests.size(); index++) {
			FeedbackRequest request = requests.get(index);
			Feedback response = response(501L + index, 11L + index, request.getEmployeeId());
			Feedback secondResponse = response(601L + index, 21L + index, request.getEmployeeId());
			when(feedbackRepository.findByFeedbackRequestId(request.getId()))
					.thenReturn(List.of(response, secondResponse));
			when(answerRepository.findByFeedbackIdIn(List.of(response.getId())))
					.thenReturn(List.of(answer(response, 10L, scores[index], null)));
			when(answerRepository.findByFeedbackIdIn(List.of(secondResponse.getId())))
					.thenReturn(List.of(answer(secondResponse, 10L, scores[index], null)));
		}

		assertEquals(new BigDecimal("4.00"), service.getApprovedRating(1L, 2026));
		assertEquals(new BigDecimal("4.00"), service.getApprovedRating(2L, 2026));
		assertEquals(new BigDecimal("2.00"), service.getApprovedRating(3L, 2026));
		assertEquals(new BigDecimal("1.00"), service.getApprovedRating(4L, 2026));
		var summary = service.getApprovedSummary(100L, 1L);
		assertEquals(true, summary.isCategorySummaryReleased());
		assertEquals(new BigDecimal("4.00"), summary.getFinalScore());
		assertEquals(1, summary.getQuestionSummaries().size());
		assertEquals(new BigDecimal("4"), summary.getQuestionSummaries().get(0).getQuartileRating());

		when(systemConfigRepository.findByConfigKey("feedback.360.percentile.lower"))
				.thenReturn(Optional.of(config("feedback.360.percentile.lower", "10")));
		when(systemConfigRepository.findByConfigKey("feedback.360.percentile.median"))
				.thenReturn(Optional.of(config("feedback.360.percentile.median", "20")));
		when(systemConfigRepository.findByConfigKey("feedback.360.percentile.upper"))
				.thenReturn(Optional.of(config("feedback.360.percentile.upper", "30")));
		assertEquals(new BigDecimal("1.00"), service.getApprovedRating(3L, 2026));
	}

	@Test
	void buildsApproved360ReportWithAnonymousQuestionAndCompetencyComparisons() {
		FeedbackRequestRepository requestRepository = mock(FeedbackRequestRepository.class);
		FeedbackRepository feedbackRepository = mock(FeedbackRepository.class);
		FeedbackAnswerRepository answerRepository = mock(FeedbackAnswerRepository.class);
		FeedbackQuestionRepository questionRepository = mock(FeedbackQuestionRepository.class);
		FeedbackRequestQuestionRepository requestQuestionRepository = mock(FeedbackRequestQuestionRepository.class);
		FeedbackCycleRepository cycleRepository = mock(FeedbackCycleRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		RatingScaleRepository ratingScaleRepository = mock(RatingScaleRepository.class);
		SystemConfigRepository systemConfigRepository = mock(SystemConfigRepository.class);
		Feedback360ReportService service = new Feedback360ReportService(requestRepository,
				mock(FeedbackRequestReviewerRepository.class), feedbackRepository,
				answerRepository, questionRepository, requestQuestionRepository, cycleRepository,
				mock(PerformanceCycleRepository.class), employeeRepository,
				ratingScaleRepository, systemConfigRepository);

		FeedbackCycle cycle = new FeedbackCycle();
		cycle.setId(50L);
		cycle.setCycleName("Annual 360");
		cycle.setCycleYear(2026);
		cycle.setStatus("RESULTS_APPROVED");
		FeedbackRequest target = request(100L, 1L);
		target.setRequestCode("SR2026-01");
		target.setStatus("COMPLETED");
		FeedbackRequest peer = request(200L, 2L);
		peer.setStatus("COMPLETED");
		List<FeedbackRequestQuestion> questions = List.of(
				question(10L, "Sets direction", "Leadership", 1),
				question(11L, "Communicates direction", "Leadership", 2),
				question(20L, "Responds to change", "Adaptability", 3),
				question(30L, "Works collaboratively", "Collaboration", 4),
				question(40L, "Engages stakeholders", "Stakeholder Engagement", 5),
				question(41L, "Maintains stakeholder relationships", "Stakeholder Engagement", 6),
				question(42L, "Overall, please rate the effectiveness of this employee as a leader",
						"Leadership", 7));
		when(requestRepository.findByEmployeeIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(target));
		when(requestRepository.findById(100L)).thenReturn(Optional.of(target));
		when(requestRepository.findByContextTypeAndContextIdAndFeedbackType("FEEDBACK_CYCLE", 50L, "360"))
				.thenReturn(List.of(target, peer));
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(100L))
				.thenReturn(questions);
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(200L))
				.thenReturn(questions);
		when(cycleRepository.findById(50L)).thenReturn(Optional.of(cycle));
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc()).thenReturn(List.of(ratingScale(5)));
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(employee(1L, "Target Executive")));
		when(employeeRepository.findById(2L)).thenReturn(Optional.of(employee(2L, "Peer Executive")));
		when(systemConfigRepository.findByConfigKey(anyString())).thenReturn(Optional.empty());
		Feedback self = response(501L, 1L, 1L);
		self.setFeedbackSource("SELF");
		List<Feedback> targetResponses = List.of(self, response(502L, 11L, 1L), response(503L, 12L, 1L));
		List<Feedback> peerResponses = List.of(response(504L, 21L, 2L), response(505L, 22L, 2L));
		when(feedbackRepository.findByFeedbackRequestId(100L)).thenReturn(targetResponses);
		when(feedbackRepository.findByFeedbackRequestId(200L)).thenReturn(peerResponses);

		String[] targetScores = {"10", "6", "12", "12", "8", "4", "8"};
		String[] peerScores = {"4", "4", "4", "4", "12", "12", "12"};
		String[] selfScores = {"9", "8", "7", "5", "3", "2", "7"};
		List<FeedbackAnswer> selfAnswers = new ArrayList<>();
		List<FeedbackAnswer> targetAnswersOne = new ArrayList<>();
		List<FeedbackAnswer> targetAnswersTwo = new ArrayList<>();
		List<FeedbackAnswer> peerAnswersOne = new ArrayList<>();
		List<FeedbackAnswer> peerAnswersTwo = new ArrayList<>();
		for (int index = 0; index < questions.size(); index++) {
			FeedbackRequestQuestion question = questions.get(index);
			selfAnswers.add(answer(self, question.getQuestionId(), selfScores[index], null));
			targetAnswersOne.add(answer(targetResponses.get(1), question.getQuestionId(), targetScores[index], null));
			if (index != 2) {
				targetAnswersTwo.add(answer(targetResponses.get(2), question.getQuestionId(), targetScores[index], null));
			}
			peerAnswersOne.add(answer(peerResponses.get(0), question.getQuestionId(), peerScores[index], null));
			peerAnswersTwo.add(answer(peerResponses.get(1), question.getQuestionId(), peerScores[index], null));
		}
		when(answerRepository.findByFeedbackIdIn(List.of(self.getId()))).thenReturn(selfAnswers);
		when(answerRepository.findByFeedbackIdIn(List.of(targetResponses.get(1).getId())))
				.thenReturn(targetAnswersOne);
		when(answerRepository.findByFeedbackIdIn(List.of(targetResponses.get(2).getId())))
				.thenReturn(targetAnswersTwo);
		when(answerRepository.findByFeedbackIdIn(List.of(peerResponses.get(0).getId())))
				.thenReturn(peerAnswersOne);
		when(answerRepository.findByFeedbackIdIn(List.of(peerResponses.get(1).getId())))
				.thenReturn(peerAnswersTwo);

		var reports = service.getApprovedFinalReportsForEmployee(1L);

		assertEquals(1, reports.size());
		var report = reports.get(0);
		assertEquals(true, report.scoreReleased());
		assertEquals("SR2026-01", report.feedbackCode());
		assertEquals(new BigDecimal("2.29"), report.finalScore());
		assertEquals(1L, report.employeeId());
		assertEquals(2, report.raterCount());
		assertEquals(0, new BigDecimal("100").compareTo(report.questions().get(0).percentileRank()));
		assertEquals(new BigDecimal("9"), report.questions().get(0).selfAverageScore());
		assertEquals(0, new BigDecimal("6.1").compareTo(report.questions().get(0).p35Score()));
		assertEquals(0, new BigDecimal("7").compareTo(report.questions().get(0).p50Score()));
		assertEquals(0, new BigDecimal("8.5").compareTo(report.questions().get(0).p75Score()));
		assertEquals(0, new BigDecimal("10").compareTo(report.questions().get(0).p100Score()));
		assertEquals(2, report.questions().get(0).validResponseCount());
		assertEquals(0, report.questions().get(0).topBoxResponseCount());
		assertEquals(new BigDecimal("0.00"), report.questions().get(0).topBoxPercentage());
		assertEquals(new BigDecimal("-1.00"), report.questions().get(0).selfOthersDifference());
		assertEquals(3, report.strengths().size());
		assertEquals(1, report.developmentNeeds().size());
		assertEquals("Sets direction", report.strengths().get(0).questionText());
		assertEquals(0, new BigDecimal("10").compareTo(report.strengths().get(0).averageScore()));
		assertEquals(0, new BigDecimal("8.5")
				.compareTo(report.strengths().get(0).percentileBenchmarkScore()));
		assertEquals("Maintains stakeholder relationships", report.developmentNeeds().get(0).questionText());
		assertEquals(0, new BigDecimal("4").compareTo(report.developmentNeeds().get(0).averageScore()));
		assertEquals(0, new BigDecimal("8")
				.compareTo(report.developmentNeeds().get(0).percentileBenchmarkScore()));
		assertTrue(report.strengths().stream().noneMatch(result ->
				result.questionText().contains("Overall, please rate")));
		assertTrue(report.developmentNeeds().stream().noneMatch(result ->
				result.questionText().contains("Overall, please rate")));
		assertEquals("Stakeholder Engagement", report.competencies().get(3).category());
		assertEquals(0, new BigDecimal("2.5").compareTo(report.competencies().get(3).selfAverageScore()));
		assertEquals(0, new BigDecimal("6").compareTo(report.competencies().get(3).othersAverageScore()));
		assertEquals(1, report.questions().get(2).validResponseCount());
		assertEquals(1, report.questions().get(2).topBoxResponseCount());
		assertEquals(new BigDecimal("100.00"), report.questions().get(2).topBoxPercentage());
		assertEquals(4, report.selfRadarPoints().split(" ").length);
		assertEquals(4, report.othersRadarPoints().split(" ").length);
	}

	@Test
	void includesSubmittedRatingsWhenApprovedCycleClosedAnIncompleteAssignment() {
		FeedbackRequestRepository requestRepository = mock(FeedbackRequestRepository.class);
		FeedbackRepository feedbackRepository = mock(FeedbackRepository.class);
		FeedbackAnswerRepository answerRepository = mock(FeedbackAnswerRepository.class);
		FeedbackQuestionRepository questionRepository = mock(FeedbackQuestionRepository.class);
		FeedbackRequestQuestionRepository requestQuestionRepository = mock(FeedbackRequestQuestionRepository.class);
		FeedbackCycleRepository cycleRepository = mock(FeedbackCycleRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		RatingScaleRepository ratingScaleRepository = mock(RatingScaleRepository.class);
		SystemConfigRepository systemConfigRepository = mock(SystemConfigRepository.class);
		Feedback360ReportService service = new Feedback360ReportService(requestRepository,
				mock(FeedbackRequestReviewerRepository.class), feedbackRepository,
				answerRepository, questionRepository, requestQuestionRepository, cycleRepository,
				mock(PerformanceCycleRepository.class), employeeRepository,
				ratingScaleRepository, systemConfigRepository);

		FeedbackCycle cycle = new FeedbackCycle();
		cycle.setId(50L);
		cycle.setCycleName("Annual 360");
		cycle.setCycleYear(2026);
		cycle.setStatus("RESULTS_APPROVED");
		FeedbackRequest request = request(100L, 1L);
		request.setRequestCode("SR2026-01");
		request.setStatus("EXPIRED");
		FeedbackRequest inProgress = request(200L, 2L);
		inProgress.setStatus("IN_PROGRESS");
		FeedbackRequestQuestion question = question(10L, "Performance");
		Feedback response = response(501L, 11L, 1L);
		Feedback inProgressResponse = response(502L, 12L, 2L);
		when(requestRepository.findByEmployeeIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(request));
		when(requestRepository.findByContextTypeAndContextIdAndFeedbackType("FEEDBACK_CYCLE", 50L, "360"))
				.thenReturn(List.of(request, inProgress));
		when(requestRepository.findById(100L)).thenReturn(Optional.of(request));
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(100L))
				.thenReturn(List.of(question));
		when(requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(200L))
				.thenReturn(List.of(question));
		when(feedbackRepository.findByFeedbackRequestId(100L)).thenReturn(List.of(response));
		when(feedbackRepository.findByFeedbackRequestId(200L)).thenReturn(List.of(inProgressResponse));
		when(answerRepository.findByFeedbackIdIn(List.of(501L)))
				.thenReturn(List.of(answer(response, 10L, "2.30", null)));
		when(answerRepository.findByFeedbackIdIn(List.of(502L)))
				.thenReturn(List.of(answer(inProgressResponse, 10L, "10.00", null)));
		when(cycleRepository.findById(50L)).thenReturn(Optional.of(cycle));
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc()).thenReturn(List.of(ratingScale(5)));
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(employee(1L, "Appraisee")));
		when(employeeRepository.findById(2L)).thenReturn(Optional.of(employee(2L, "Pending Appraisee")));
		when(systemConfigRepository.findByConfigKey(anyString())).thenReturn(Optional.empty());

		var reports = service.getApprovedFinalReportsForEmployee(1L);

		assertEquals(1, reports.size());
		assertEquals("SR2026-01", reports.get(0).feedbackCode());
		assertTrue(reports.get(0).scoreReleased());
		assertEquals(1, reports.get(0).raterCount());
		assertEquals(0, new BigDecimal("2.3").compareTo(reports.get(0).questions().get(0).othersAverageScore()));
		assertEquals(0, new BigDecimal("6.15").compareTo(reports.get(0).questions().get(0).p50Score()));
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
		return question(id, text, null, 1);
	}

	private FeedbackRequestQuestion question(Long id, String text, String category, int displayOrder) {
		FeedbackRequestQuestion question = new FeedbackRequestQuestion();
		question.setQuestionId(id);
		question.setQuestionText(text);
		question.setCategory(category);
		question.setDisplayOrder(displayOrder);
		return question;
	}

	private RatingScale ratingScale(double value) {
		RatingScale scale = new RatingScale();
		scale.setRatingValue(value);
		return scale;
	}

	private RatingScale ratingScale(double value, double minimum, double maximum) {
		RatingScale scale = ratingScale(value);
		scale.setMinimumScore(minimum);
		scale.setMaximumScore(maximum);
		return scale;
	}

	private SystemConfig config(String key, String value) {
		SystemConfig config = new SystemConfig();
		config.setConfigKey(key);
		config.setConfigValue(value);
		config.setActive(true);
		return config;
	}

	private Employee employee(Long id, String name) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setEmployeeName(name);
		return employee;
	}
}
