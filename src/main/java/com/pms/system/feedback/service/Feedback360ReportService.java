package com.pms.system.feedback.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.dto.Feedback360FinalReportDTO;
import com.pms.system.pms.dto.Feedback360ReportDTO;
import com.pms.system.pms.dto.Feedback360SummaryDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Feedback;
import com.pms.system.pms.entity.FeedbackAnswer;
import com.pms.system.pms.entity.FeedbackCycle;
import com.pms.system.pms.entity.FeedbackQuestion;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.FeedbackRequestReviewer;
import com.pms.system.pms.entity.FeedbackRequestQuestion;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.enums.AppraisalCycleType;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.repository.FeedbackAnswerRepository;
import com.pms.system.pms.repository.FeedbackCycleRepository;
import com.pms.system.pms.repository.FeedbackQuestionRepository;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestQuestionRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.FeedbackRequestReviewerRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.pms.repository.SystemConfigRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.systemconfig.Feedback360ScoreMapping;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class Feedback360ReportService {

	private static final BigDecimal PERCENT = BigDecimal.valueOf(100);

	private final FeedbackRequestRepository feedbackRequestRepository;
	private final FeedbackRequestReviewerRepository feedbackRequestReviewerRepository;
	private final FeedbackRepository feedbackRepository;
	private final FeedbackAnswerRepository feedbackAnswerRepository;
	private final FeedbackQuestionRepository feedbackQuestionRepository;
	private final FeedbackRequestQuestionRepository feedbackRequestQuestionRepository;
	private final FeedbackCycleRepository feedbackCycleRepository;
	private final PerformanceCycleRepository performanceCycleRepository;
	private final EmployeeRepository employeeRepository;
	private final RatingScaleRepository ratingScaleRepository;
	private final SystemConfigRepository systemConfigRepository;

	public Feedback360ReportDTO getReport(Long requestId) {
		return aggregateReport(getDetailedReport(requestId));
	}

	public Feedback360ReportDTO getIndividualDetailedReport(Long requestId) {
		FeedbackRequest selectedRequest = feedbackRequestRepository.findById(requestId)
				.filter(request -> "360".equalsIgnoreCase(request.getFeedbackType()))
				.orElseThrow(() -> new IllegalArgumentException("360 feedback assignment not found."));
		Feedback360ReportDTO report = getDetailedReport(requestId);
		List<Feedback360ReportDTO.AppraiseeResult> selectedAppraisees = report.getAppraisees().stream()
				.filter(appraisee -> Objects.equals(appraisee.getEmployeeId(), selectedRequest.getEmployeeId()))
				.toList();
		report.setAppraisees(selectedAppraisees);
		if (selectedAppraisees.isEmpty()) {
			return report;
		}

		Feedback360ReportDTO.AppraiseeResult appraisee = selectedAppraisees.get(0);
		List<Feedback> externalResponses = feedbackRepository
				.findByFeedbackRequestId(selectedRequest.getId()).stream()
				.filter(response -> !isSelf(response, selectedRequest))
				.sorted(Comparator.comparing(Feedback::getId)).toList();
		if (externalResponses.size() != appraisee.getEvaluatorScores().size()) {
			throw new IllegalStateException("The selected appraisee's evaluator responses do not match the report.");
		}
		AnnualCycleInfo cycle = getAnnualCycleInfo(selectedRequest.getContextType(), selectedRequest.getContextId());
		for (int index = 0; index < externalResponses.size(); index++) {
			Feedback response = externalResponses.get(index);
			Employee evaluator = employeeRepository.findById(response.getReviewerId())
					.orElseThrow(() -> new IllegalStateException(
							"The employee profile for a 360 evaluator could not be found."));
			String employeeCode = evaluator.getEmployeeCode();
			if (employeeCode == null || employeeCode.isBlank()) {
				throw new IllegalStateException("An employee code is required to identify a 360 evaluator.");
			}
			appraisee.getEvaluatorScores().get(index)
					.setLabel(evaluatorReference(employeeCode, cycle.year(), selectedRequest.getContextId()));
		}
		return report;
	}

	public Feedback360ReportDTO getDetailedReport(Long requestId) {
		FeedbackRequest selectedRequest = feedbackRequestRepository.findById(requestId)
				.filter(request -> "360".equalsIgnoreCase(request.getFeedbackType()))
				.orElseThrow(() -> new IllegalArgumentException("360 feedback assignment not found."));
		if (!isAnnualCycleContext(selectedRequest.getContextType())
				|| selectedRequest.getContextId() == null) {
			throw new IllegalStateException("This 360 assignment is not linked to an annual performance cycle.");
		}

		Long cycleId = selectedRequest.getContextId();
		List<FeedbackRequest> cycleRequests = feedbackRequestRepository
				.findByContextTypeAndContextIdAndFeedbackType(selectedRequest.getContextType(), cycleId, "360");
		Map<Long, FeedbackRequestQuestion> questionsById = new HashMap<>();
		Map<Long, List<Feedback>> responsesByEmployeeId = new HashMap<>();
		Map<Long, Integer> responseCounts = new HashMap<>();
		Map<Long, Integer> selfResponseCounts = new HashMap<>();

		for (FeedbackRequest request : cycleRequests) {
			List<FeedbackRequestQuestion> assignedQuestions = feedbackRequestQuestionRepository
					.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(request.getId());
			if (assignedQuestions.isEmpty()) {
				feedbackQuestionRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc().forEach(question ->
						questionsById.putIfAbsent(question.getId(), snapshot(question)));
			} else {
				assignedQuestions.forEach(question -> questionsById.putIfAbsent(question.getQuestionId(), question));
			}

			List<Feedback> responses = feedbackRepository.findByFeedbackRequestId(request.getId());
			List<Feedback> externalResponses = responses.stream().filter(response -> !isSelf(response, request))
					.sorted(Comparator.comparing(Feedback::getId)).toList();
			List<Feedback> selfResponses = responses.stream().filter(response -> isSelf(response, request))
					.sorted(Comparator.comparing(Feedback::getId)).toList();
			responseCounts.merge(request.getEmployeeId(), externalResponses.size(), Integer::sum);
			selfResponseCounts.merge(request.getEmployeeId(), selfResponses.size(), Integer::sum);
			responsesByEmployeeId.computeIfAbsent(request.getEmployeeId(), ignored -> new ArrayList<>())
					.addAll(responses);
		}

		List<FeedbackRequestQuestion> questions = questionsById.values().stream()
				.sorted(Comparator.comparing(FeedbackRequestQuestion::getDisplayOrder,
								Comparator.nullsLast(Integer::compareTo))
						.thenComparing(FeedbackRequestQuestion::getQuestionId))
				.toList();
		AnnualCycleInfo cycle = getAnnualCycleInfo(selectedRequest.getContextType(), cycleId);
		if (ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc().isEmpty()) {
			throw new IllegalStateException("Configure an active rating scale to calculate 360 results.");
		}
		BigDecimal maximumRating = Feedback360ScoreMapping.load(systemConfigRepository).maximumScore();

		Feedback360ReportDTO report = new Feedback360ReportDTO();
		report.setCycleName(cycle.name() + " (" + cycle.year() + ")");
		report.setQuestions(questions.stream().map(question -> {
			Feedback360ReportDTO.QuestionResult result = new Feedback360ReportDTO.QuestionResult();
			result.setQuestionId(question.getQuestionId());
			result.setQuestionText(question.getQuestionText());
			result.setCategory(question.getCategory());
			return result;
		}).toList());

		report.setAppraisees(cycleRequests.stream().map(FeedbackRequest::getEmployeeId).distinct()
				.map(employeeId -> employeeRepository.findById(employeeId).orElse(null))
				.filter(Objects::nonNull)
				.map(employee -> createAppraiseeResult(employee, responsesByEmployeeId.getOrDefault(employee.getId(),
						List.of()), responseCounts.getOrDefault(employee.getId(), 0),
						selfResponseCounts.getOrDefault(employee.getId(), 0), questions, questionsById, maximumRating))
				.sorted(Comparator.comparing(Feedback360ReportDTO.AppraiseeResult::getEmployeeName,
						String.CASE_INSENSITIVE_ORDER))
				.toList());
		return report;
	}

	private String evaluatorReference(String employeeCode, int cycleYear, Long cycleId) {
		UUID reference = UUID.nameUUIDFromBytes(
				(employeeCode + ":" + cycleYear + ":" + cycleId).getBytes(StandardCharsets.UTF_8));
		long referenceNumber = Long.remainderUnsigned(reference.getMostSignificantBits(), 100_000_000L);
		return employeeCode + cycleYear + String.format(Locale.ROOT, "%08d", referenceNumber);
	}

	private Feedback360ReportDTO aggregateReport(Feedback360ReportDTO report) {
		Map<Long, Map<Long, BigDecimal>> questionAverages = getQuestionAverages(report);
		for (Feedback360ReportDTO.AppraiseeResult appraisee : report.getAppraisees()) {
			clearSelfDetails(appraisee);

			Map<Long, BigDecimal> averages = questionAverages.getOrDefault(appraisee.getEmployeeId(), Map.of());
			List<Feedback360ReportDTO.EvaluatorQuestionScore> questionScores = report.getQuestions().stream()
					.map(question -> {
						Feedback360ReportDTO.EvaluatorQuestionScore score =
								new Feedback360ReportDTO.EvaluatorQuestionScore();
						score.setQuestionId(question.getQuestionId());
						score.setScore(averages.get(question.getQuestionId()));
						return score;
					})
					.toList();
			List<BigDecimal> scoredAverages = questionScores.stream().map(
					Feedback360ReportDTO.EvaluatorQuestionScore::getScore).filter(Objects::nonNull).toList();
			Feedback360ReportDTO.EvaluatorResult aggregate = new Feedback360ReportDTO.EvaluatorResult();
			aggregate.setLabel("External evaluator aggregate");
			aggregate.setAverageScore(scoredAverages.isEmpty() ? null
					: scoredAverages.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
							.divide(BigDecimal.valueOf(scoredAverages.size()), 2, RoundingMode.HALF_UP));
			aggregate.setQuestionScores(questionScores);
			appraisee.setEvaluatorScores(List.of(aggregate));
		}
		return report;
	}

	public BigDecimal getApprovedRating(Long employeeId, Integer appraisalYear) {
		if (employeeId == null || appraisalYear == null) {
			throw new IllegalArgumentException("Employee and appraisal year are required for 360 scoring.");
		}
		List<PerformanceCycle> performanceCycles = performanceCycleRepository
				.findByPerformanceYearOrderByStartDateDesc(appraisalYear).stream()
				.filter(cycle -> cycle.getCycleType() == AppraisalCycleType.ANNUAL).toList();
		String contextType;
		Long contextId;
		AnnualCycleInfo cycle;
		if (!performanceCycles.isEmpty() && performanceCycles.size() != 1) {
			throw new IllegalStateException("Exactly one annual performance cycle must exist for appraisal year "
					+ appraisalYear + ".");
		}
		PerformanceCycle performanceCycle = performanceCycles.isEmpty() ? null : performanceCycles.get(0);
		List<FeedbackCycle> legacyCycles = feedbackCycleRepository.findAllByOrderByCycleYearDescStartDateDesc()
				.stream().filter(value -> appraisalYear.equals(value.getCycleYear())).toList();
		if (performanceCycle != null
				&& (performanceCycle.getAnnual360Status() != null || legacyCycles.isEmpty())) {
			PerformanceCycle selectedCycle = performanceCycle;
			cycle = new AnnualCycleInfo(selectedCycle.getCycleName(), selectedCycle.getPerformanceYear(),
					selectedCycle.getAnnual360Status());
			contextType = "PERFORMANCE_CYCLE";
			contextId = selectedCycle.getId();
		} else if (!legacyCycles.isEmpty()) {
			if (legacyCycles.size() != 1) {
				throw new IllegalStateException("Exactly one annual 360 cycle must exist for appraisal year "
						+ appraisalYear + ".");
			}
			FeedbackCycle legacyCycle = legacyCycles.get(0);
			cycle = new AnnualCycleInfo(legacyCycle.getCycleName(), legacyCycle.getCycleYear(),
					legacyCycle.getStatus());
			contextType = "FEEDBACK_CYCLE";
			contextId = legacyCycle.getId();
		} else if (performanceCycle != null) {
			cycle = new AnnualCycleInfo(performanceCycle.getCycleName(), performanceCycle.getPerformanceYear(),
					performanceCycle.getAnnual360Status());
			contextType = "PERFORMANCE_CYCLE";
			contextId = performanceCycle.getId();
		} else {
			throw new IllegalStateException("Exactly one annual 360 cycle must exist for appraisal year "
					+ appraisalYear + ".");
		}
		if (!isApproved(cycle.status())) {
			throw new IllegalStateException("Annual 360 results must be approved before appraisal scoring.");
		}
		List<FeedbackRequest> matchingRequests = feedbackRequestRepository
				.findByContextTypeAndContextIdAndFeedbackType(contextType, contextId, "360")
				.stream().filter(request -> employeeId.equals(request.getEmployeeId())).toList();
		if (matchingRequests.size() != 1) {
			throw new IllegalStateException("Exactly one annual 360 assignment must exist for this employee and year.");
		}
		FeedbackRequest request = matchingRequests.get(0);
		if (!"COMPLETED".equalsIgnoreCase(request.getStatus())) {
			throw new IllegalStateException("The employee's annual 360 assignment must be completed before scoring.");
		}

		Feedback360ReportDTO report = getDetailedReport(request.getId());
		Feedback360ReportDTO.AppraiseeResult appraisee = report.getAppraisees().stream()
				.filter(result -> employeeId.equals(result.getEmployeeId()))
				.findFirst()
				.orElseThrow(() -> new IllegalStateException("No 360 results were found for the employee."));
		Map<Long, Map<Long, BigDecimal>> questionAverages = getQuestionAverages(report);
		if (!hasQuestionAveragesForEveryQuestion(report, questionAverages, employeeId)) {
			throw new IllegalStateException(
					"At least one external response is required for every 360 question before scoring.");
		}
		Map<Long, BigDecimal> questionRatings = getQuestionQuartileRatings(report, questionAverages, employeeId,
				getPercentileThresholds());
		return averageRatings(questionRatings, report.getQuestions().size());
	}

	public List<Feedback360FinalReportDTO> getApprovedFinalReportsForEmployee(Long employeeId) {
		if (employeeId == null) {
			throw new IllegalArgumentException("An employee is required to retrieve approved 360 summaries.");
		}
		return feedbackRequestRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream()
				.filter(request -> "360".equalsIgnoreCase(request.getFeedbackType())
						&& isAnnualCycleContext(request.getContextType())
						&& request.getContextId() != null
						&& ("COMPLETED".equalsIgnoreCase(request.getStatus())
								|| "EXPIRED".equalsIgnoreCase(request.getStatus())))
				.filter(this::isApprovedRequestCycle)
				.map(request -> buildApprovedFinalReport(request, employeeId))
				.toList();
	}

	public Map<String, BigDecimal> getApprovedReviewerCategoryAverages(Long employeeId, Integer appraisalYear) {
		if (employeeId == null || appraisalYear == null) {
			throw new IllegalArgumentException("Employee and appraisal year are required for category summaries.");
		}
		Map<Long, String> categoriesByReviewer = new HashMap<>();
		Map<Long, Feedback> responsesById = new HashMap<>();
		Map<String, List<BigDecimal>> scoresByCategory = new HashMap<>();
		for (FeedbackRequest request : feedbackRequestRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId)) {
			if (!"360".equalsIgnoreCase(request.getFeedbackType())
					|| !isAnnualCycleContext(request.getContextType()) || request.getContextId() == null
					|| !("COMPLETED".equalsIgnoreCase(request.getStatus())
							|| "EXPIRED".equalsIgnoreCase(request.getStatus()))
					|| !isApprovedRequestCycle(request)
					|| !Objects.equals(
							getAnnualCycleInfo(request.getContextType(), request.getContextId()).year(), appraisalYear)) {
				continue;
			}
			categoriesByReviewer.clear();
			for (FeedbackRequestReviewer assignment : feedbackRequestReviewerRepository
					.findByFeedbackRequestId(request.getId())) {
				if (assignment.getReviewerId() != null && assignment.getReviewerType() != null) {
					categoriesByReviewer.put(assignment.getReviewerId(),
							assignment.getReviewerType().trim().toUpperCase(Locale.ROOT));
				}
			}
			List<Feedback> responses = feedbackRepository.findByFeedbackRequestId(request.getId());
			responsesById.clear();
			responses.forEach(response -> responsesById.put(response.getId(), response));
			if (responsesById.isEmpty()) {
				continue;
			}
			for (FeedbackAnswer answer : feedbackAnswerRepository.findByFeedbackIdIn(responsesById.keySet())) {
				Feedback response = responsesById.get(answer.getFeedback().getId());
				if (response == null || answer.getScore() == null) {
					continue;
				}
				String category = isSelf(response, request) ? "SELF"
						: categoriesByReviewer.get(response.getReviewerId());
				if (category != null) {
					scoresByCategory.computeIfAbsent(category, ignored -> new ArrayList<>()).add(answer.getScore());
				}
			}
		}
		Map<String, BigDecimal> averages = new HashMap<>();
		scoresByCategory.forEach((category, scores) -> averages.put(category, average(scores)));
		return Map.copyOf(averages);
	}

	private Feedback360FinalReportDTO buildApprovedFinalReport(FeedbackRequest request, Long employeeId) {
		Feedback360ReportDTO report = getDetailedReport(request.getId());
		Feedback360ReportDTO.AppraiseeResult appraisee = report.getAppraisees().stream()
				.filter(result -> employeeId.equals(result.getEmployeeId()))
				.findFirst()
				.orElseThrow(() -> new IllegalStateException("No 360 results were found for the employee."));
		AnnualCycleInfo cycle = getAnnualCycleInfo(request.getContextType(), request.getContextId());
		Employee employee = employeeRepository.findById(employeeId)
				.orElseThrow(() -> new IllegalStateException("The 360 appraisee's employee profile was not found."));
		String designation = employee.getPositionJobTitle();
		String employeeName = appraisee.getEmployeeName() == null
				? employee.getEmployeeName() : appraisee.getEmployeeName();
		String cycleName = cycle.name();
		Map<Long, Map<Long, BigDecimal>> questionAverages = getQuestionAverages(report);
		PercentileThresholds thresholds = getPercentileThresholds();
		Feedback360ScoreMapping scoreMapping = Feedback360ScoreMapping.load(systemConfigRepository);
		BigDecimal maximumScore = scoreMapping.maximumScore();
		if (!hasQuestionAveragesForEveryQuestion(report, questionAverages, employeeId)) {
			return new Feedback360FinalReportDTO(cycleName, cycle.year(), employeeName, designation,
					employee.getDepartment(), request.getRequestCode(), false, null,
					"The 360 score is unavailable until at least one external response is submitted for every question.",
					List.of(), List.of(), List.of(), List.of(), "", "", employee.getId(),
					appraisee.getResponseCount(), thresholds.lower(), thresholds.median(), thresholds.upper(),
					scoreMappingResult(scoreMapping));
		}

		Map<Long, BigDecimal> averages = questionAverages.get(employeeId);
		Map<Long, BigDecimal> percentileRanks = getQuestionPercentileRanks(report, questionAverages, employeeId);
		Map<Long, QuestionPercentileCutoffs> cutoffs =
				getQuestionPercentileCutoffs(report, questionAverages, thresholds);
		Map<Long, BigDecimal> ratings = getQuestionQuartileRatings(
				report, questionAverages, employeeId, cutoffs);
		BigDecimal finalScore = averageRatings(ratings, report.getQuestions().size());

		List<Feedback360FinalReportDTO.QuestionResult> questionResults = new ArrayList<>();
		for (int index = 0; index < report.getQuestions().size(); index++) {
			Feedback360ReportDTO.QuestionResult question = report.getQuestions().get(index);
			Long questionId = question.getQuestionId();
			BigDecimal othersAverage = averages.get(questionId);
			BigDecimal selfAverage = appraisee.getSelfQuestionScores().stream()
					.filter(score -> questionId.equals(score.getQuestionId()))
					.map(Feedback360ReportDTO.QuestionScore::getScore)
					.filter(Objects::nonNull)
					.findFirst()
					.orElse(null);
			QuestionPercentileCutoffs questionCutoffs = cutoffs.get(questionId);
			QuestionResponseStatistics responseStatistics =
					questionResponseStatistics(appraisee, questionId, scoreMapping);
			BigDecimal percentile = percentileRanks.get(questionId);
			BigDecimal difference = selfAverage == null ? null
					: selfAverage.subtract(othersAverage).setScale(2, RoundingMode.HALF_UP);
			Feedback360FinalReportDTO.QuestionResult result = new Feedback360FinalReportDTO.QuestionResult(
					index + 1, question.getCategory(), question.getQuestionText(), selfAverage, othersAverage,
					percentile, ratings.get(questionId), scorePercent(selfAverage, maximumScore),
					scorePercent(othersAverage, maximumScore),
					questionCutoffs.p35(), questionCutoffs.p50(), questionCutoffs.p75(), questionCutoffs.p100(),
					responseStatistics.validResponseCount(), responseStatistics.topBoxResponseCount(),
					responseStatistics.topBoxPercentage(), difference, scorePercent(questionCutoffs.p50(), maximumScore),
					scorePercent(questionCutoffs.p75(), maximumScore));
			questionResults.add(result);
		}

		List<Feedback360FinalReportDTO.CompetencyResult> competencies = buildCompetencies(
				questionResults, report.getQuestions(), questionAverages, maximumScore);
		List<Feedback360FinalReportDTO.QuestionInsight> strengths = buildQuestionInsights(
				questionResults, report.getQuestions(), cutoffs, true);
		List<Feedback360FinalReportDTO.QuestionInsight> developmentNeeds = buildQuestionInsights(
				questionResults, report.getQuestions(), cutoffs, false);
		return new Feedback360FinalReportDTO(cycleName, cycle.year(), employeeName, designation,
				employee.getDepartment(), request.getRequestCode(), true, finalScore,
				"The approved 360 score is the average quartile rating across "
						+ questionResults.size() + " assessment questions.",
				questionResults, competencies, strengths, developmentNeeds,
				radarPoints(competencies, true, maximumScore), radarPoints(competencies, false, maximumScore),
				employee.getId(),
				appraisee.getResponseCount(), thresholds.lower(), thresholds.median(), thresholds.upper(),
				scoreMappingResult(scoreMapping));
	}

	private Feedback360FinalReportDTO.ScoreMapping scoreMappingResult(Feedback360ScoreMapping scoreMapping) {
		return new Feedback360FinalReportDTO.ScoreMapping(scoreMapping.almostAlways(), scoreMapping.often(),
				scoreMapping.sometimes(), scoreMapping.rarely(), scoreMapping.never());
	}

	public Feedback360SummaryDTO getApprovedSummary(Long requestId, Long employeeId) {
		FeedbackRequest request = feedbackRequestRepository.findById(requestId)
				.filter(value -> "360".equalsIgnoreCase(value.getFeedbackType()))
				.orElseThrow(() -> new IllegalArgumentException("360 feedback assignment not found."));
		if (!isAnnualCycleContext(request.getContextType()) || request.getContextId() == null) {
			throw new IllegalStateException("This 360 assignment is not linked to an annual performance cycle.");
		}
		if (!Objects.equals(request.getEmployeeId(), employeeId)) {
			throw new IllegalArgumentException("The 360 assignment does not belong to this employee.");
		}
		AnnualCycleInfo cycle = getAnnualCycleInfo(request.getContextType(), request.getContextId());
		if (!isApproved(cycle.status())) {
			throw new IllegalStateException("360 results are not approved for release.");
		}
		if (!"COMPLETED".equalsIgnoreCase(request.getStatus())) {
			throw new IllegalStateException("The employee's annual 360 assignment is not complete.");
		}

		Feedback360ReportDTO report = getDetailedReport(requestId);
		Feedback360ReportDTO.AppraiseeResult appraisee = report.getAppraisees().stream()
				.filter(result -> employeeId.equals(result.getEmployeeId()))
				.findFirst()
				.orElseThrow(() -> new IllegalStateException("No 360 results were found for the employee."));
		Feedback360SummaryDTO summary = new Feedback360SummaryDTO();
		summary.setCycleName(report.getCycleName());
		summary.setEmployeeName(appraisee.getEmployeeName());
		Map<Long, Map<Long, BigDecimal>> questionAverages = getQuestionAverages(report);
		if (!hasQuestionAveragesForEveryQuestion(report, questionAverages, employeeId)) {
			summary.setCategorySummaryReleased(false);
			summary.setSummaryNarrative(
					"The 360 score is unavailable until at least one external response is submitted for every question.");
			summary.setQuestionSummaries(List.of());
			return summary;
		}
		summary.setCategorySummaryReleased(true);

		Map<Long, BigDecimal> ratings = getQuestionQuartileRatings(report, questionAverages, employeeId,
				getPercentileThresholds());
		BigDecimal finalScore = averageRatings(ratings, report.getQuestions().size());
		summary.setFinalScore(finalScore);
		summary.setSummaryNarrative("The approved 360 score is " + finalScore.toPlainString()
				+ " out of 4, calculated from the average quartile rating across "
				+ report.getQuestions().size() + " assessment questions.");
		Map<Long, BigDecimal> averages = questionAverages.get(employeeId);
		summary.setQuestionSummaries(report.getQuestions().stream().map(question -> {
			Feedback360SummaryDTO.QuestionSummary questionSummary = new Feedback360SummaryDTO.QuestionSummary();
			questionSummary.setQuestionText(question.getQuestionText());
			questionSummary.setCategory(question.getCategory());
			questionSummary.setAverageScore(averages.get(question.getQuestionId()));
			questionSummary.setQuartileRating(ratings.get(question.getQuestionId()));
			return questionSummary;
		}).toList());
		return summary;
	}

	private Map<Long, BigDecimal> getQuestionQuartileRatings(Feedback360ReportDTO report,
			Map<Long, Map<Long, BigDecimal>> questionAverages, Long employeeId,
			PercentileThresholds percentiles) {
		return getQuestionQuartileRatings(report, questionAverages, employeeId,
				getQuestionPercentileCutoffs(report, questionAverages, percentiles));
	}

	private Map<Long, BigDecimal> getQuestionQuartileRatings(Feedback360ReportDTO report,
			Map<Long, Map<Long, BigDecimal>> questionAverages, Long employeeId,
			Map<Long, QuestionPercentileCutoffs> cutoffsByQuestion) {
		Map<Long, BigDecimal> targetAverages = questionAverages.get(employeeId);
		if (targetAverages == null || report.getQuestions().isEmpty()) {
			throw new IllegalStateException("No 360 question results were found for the employee.");
		}
		Map<Long, BigDecimal> ratings = new HashMap<>();
		for (Feedback360ReportDTO.QuestionResult question : report.getQuestions()) {
			Long questionId = question.getQuestionId();
			BigDecimal targetScore = targetAverages.get(questionId);
			if (targetScore == null) {
				throw new IllegalStateException("The employee has no numeric 360 response for question "
						+ questionId + ".");
			}
			QuestionPercentileCutoffs cutoffs = cutoffsByQuestion.get(questionId);
			if (cutoffs == null) {
				throw new IllegalStateException("No comparable 360 scores were found for question " + questionId + ".");
			}
			ratings.put(questionId, quartileRating(targetScore, cutoffs));
		}
		return ratings;
	}

	private Map<Long, QuestionPercentileCutoffs> getQuestionPercentileCutoffs(
			Feedback360ReportDTO report,
			Map<Long, Map<Long, BigDecimal>> questionAverages,
			PercentileThresholds percentiles) {
		Map<Long, QuestionPercentileCutoffs> cutoffsByQuestion = new HashMap<>();
		for (Feedback360ReportDTO.QuestionResult question : report.getQuestions()) {
			Long questionId = question.getQuestionId();
			List<BigDecimal> cohortScores = questionAverages.values().stream()
					.map(averages -> averages.get(questionId))
					.filter(Objects::nonNull)
					.sorted()
					.toList();
			if (cohortScores.isEmpty()) {
				continue;
			}
			cutoffsByQuestion.put(questionId, new QuestionPercentileCutoffs(
					scoreAtPercentile(cohortScores, percentiles.lower()),
					scoreAtPercentile(cohortScores, percentiles.median()),
					scoreAtPercentile(cohortScores, percentiles.upper()),
					scoreAtPercentile(cohortScores, PERCENT)));
		}
		return cutoffsByQuestion;
	}

	private Map<Long, BigDecimal> getQuestionPercentileRanks(Feedback360ReportDTO report,
			Map<Long, Map<Long, BigDecimal>> questionAverages, Long employeeId) {
		Map<Long, BigDecimal> targetAverages = questionAverages.get(employeeId);
		if (targetAverages == null || report.getQuestions().isEmpty()) {
			throw new IllegalStateException("No 360 question results were found for the employee.");
		}
		Map<Long, BigDecimal> percentileRanks = new HashMap<>();
		for (Feedback360ReportDTO.QuestionResult question : report.getQuestions()) {
			Long questionId = question.getQuestionId();
			BigDecimal targetScore = targetAverages.get(questionId);
			if (targetScore == null) {
				throw new IllegalStateException("The employee has no numeric 360 response for question "
						+ questionId + ".");
			}
			List<BigDecimal> peerScores = questionAverages.values().stream()
					.map(averages -> averages.get(questionId))
					.filter(Objects::nonNull)
					.sorted()
					.toList();
			if (peerScores.isEmpty()) {
				throw new IllegalStateException("No comparable 360 scores were found for question " + questionId + ".");
			}
			percentileRanks.put(questionId, percentileRank(peerScores, targetScore));
		}
		return percentileRanks;
	}

	private List<Feedback360FinalReportDTO.CompetencyResult> buildCompetencies(
			List<Feedback360FinalReportDTO.QuestionResult> questions,
			List<Feedback360ReportDTO.QuestionResult> reportQuestions,
			Map<Long, Map<Long, BigDecimal>> questionAverages,
			BigDecimal maximumScore) {
		List<String> categories = List.of("Leadership", "Adaptability", "Collaboration", "Stakeholder Engagement");
		return categories.stream().map(category -> {
			List<Feedback360FinalReportDTO.QuestionResult> matchingQuestions = questions.stream()
					.filter(question -> !isOverallEffectivenessQuestion(question.questionText())
							&& normalizeCategory(category).equals(normalizeCategory(question.category())))
					.toList();
			List<Long> questionIds = reportQuestions.stream()
					.filter(question -> !isOverallEffectivenessQuestion(question.getQuestionText())
							&& normalizeCategory(category).equals(normalizeCategory(question.getCategory())))
					.map(Feedback360ReportDTO.QuestionResult::getQuestionId)
					.toList();
			BigDecimal othersAverage = averageScores(matchingQuestions.stream()
					.map(Feedback360FinalReportDTO.QuestionResult::othersAverageScore).toList());
			List<BigDecimal> peerCompetencyAverages = questionAverages.values().stream()
					.map(averages -> averageScores(questionIds.stream().map(averages::get).toList()))
					.filter(Objects::nonNull)
					.sorted()
					.toList();
			BigDecimal percentileRank = othersAverage == null || peerCompetencyAverages.isEmpty()
					? null : percentileRank(peerCompetencyAverages, othersAverage);
			BigDecimal selfAverage = averageScores(matchingQuestions.stream()
					.map(Feedback360FinalReportDTO.QuestionResult::selfAverageScore).toList());
			return new Feedback360FinalReportDTO.CompetencyResult(category,
					selfAverage, othersAverage, percentileRank,
					scorePercent(selfAverage, maximumScore), scorePercent(othersAverage, maximumScore));
		}).toList();
	}

	private List<Feedback360FinalReportDTO.QuestionInsight> buildQuestionInsights(
			List<Feedback360FinalReportDTO.QuestionResult> questionResults,
			List<Feedback360ReportDTO.QuestionResult> reportQuestions,
			Map<Long, QuestionPercentileCutoffs> cutoffsByQuestion,
			boolean strengths) {
		List<Feedback360FinalReportDTO.QuestionInsight> insights = new ArrayList<>();
		for (int index = 0; index < questionResults.size(); index++) {
			Feedback360FinalReportDTO.QuestionResult result = questionResults.get(index);
			if (isOverallEffectivenessQuestion(result.questionText())) {
				continue;
			}
			Long questionId = reportQuestions.get(index).getQuestionId();
			QuestionPercentileCutoffs cutoffs = cutoffsByQuestion.get(questionId);
			if (cutoffs == null || result.othersAverageScore() == null) {
				continue;
			}
			BigDecimal cutoff = strengths ? cutoffs.p75() : cutoffs.p50();
			boolean matchesCriteria = strengths
					? result.othersAverageScore().compareTo(BigDecimal.valueOf(8)) >= 0
							&& result.othersAverageScore().compareTo(cutoff) >= 0
					: result.othersAverageScore().compareTo(BigDecimal.valueOf(6)) <= 0
							&& result.othersAverageScore().compareTo(cutoff) < 0;
			if (matchesCriteria) {
				insights.add(new Feedback360FinalReportDTO.QuestionInsight(result.questionNumber(),
						result.category(), result.questionText(), result.othersAverageScore(), cutoff));
			}
		}
		return List.copyOf(insights);
	}

	private boolean isOverallEffectivenessQuestion(String questionText) {
		if (questionText == null) {
			return false;
		}
		String normalized = questionText.toLowerCase(Locale.ROOT);
		return normalized.contains("overall") && normalized.contains("effectiveness");
	}

	private String normalizeCategory(String category) {
		return category == null ? "" : category.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
	}

	private BigDecimal averageScores(List<BigDecimal> scores) {
		List<BigDecimal> presentScores = scores.stream().filter(Objects::nonNull).toList();
		if (presentScores.isEmpty()) {
			return null;
		}
		return presentScores.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
				.divide(BigDecimal.valueOf(presentScores.size()), 12, RoundingMode.HALF_UP);
	}

	private BigDecimal scorePercent(BigDecimal score, BigDecimal maximumScore) {
		if (score == null) {
			return BigDecimal.ZERO;
		}
		return score.multiply(PERCENT).divide(maximumScore, 2, RoundingMode.HALF_UP)
				.max(BigDecimal.ZERO).min(PERCENT);
	}

	private String radarPoints(
			List<Feedback360FinalReportDTO.CompetencyResult> competencies,
			boolean self,
			BigDecimal maximumScore) {
		double centerX = 260;
		double centerY = 210;
		double radius = 150;
		StringBuilder points = new StringBuilder();
		for (int index = 0; index < competencies.size(); index++) {
			Feedback360FinalReportDTO.CompetencyResult competency = competencies.get(index);
			BigDecimal score = self ? competency.selfAverageScore() : competency.othersAverageScore();
			double scaledRadius = score == null ? 0 : score.doubleValue() / maximumScore.doubleValue() * radius;
			double angle = Math.toRadians(-90.0 + index * 90.0);
			double x = centerX + Math.cos(angle) * scaledRadius;
			double y = centerY + Math.sin(angle) * scaledRadius;
			if (index > 0) {
				points.append(' ');
			}
			points.append(String.format(Locale.ROOT, "%.2f,%.2f", x, y));
		}
		return points.toString();
	}

	private BigDecimal averageRatings(Map<Long, BigDecimal> ratings, int questionCount) {
		if (questionCount == 0 || ratings.size() != questionCount) {
			throw new IllegalStateException("The employee's 360 question scores are incomplete.");
		}
		return ratings.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add)
				.divide(BigDecimal.valueOf(questionCount), 2, RoundingMode.HALF_UP);
	}

	private void clearSelfDetails(Feedback360ReportDTO.AppraiseeResult appraisee) {
		appraisee.setSelfResponseCount(0);
		appraisee.setSelfTotalScore(null);
		appraisee.setSelfAverageScore(null);
		appraisee.setSelfPercentageScore(null);
		appraisee.setSelfQuestionScores(List.of());
	}

	private Map<Long, Map<Long, BigDecimal>> getQuestionAverages(Feedback360ReportDTO report) {
		Map<Long, Map<Long, BigDecimal>> averagesByEmployee = new HashMap<>();
		for (Feedback360ReportDTO.AppraiseeResult appraisee : report.getAppraisees()) {
			Map<Long, List<BigDecimal>> scoresByQuestion = new HashMap<>();
			for (Feedback360ReportDTO.EvaluatorResult evaluator : appraisee.getEvaluatorScores()) {
				for (Feedback360ReportDTO.EvaluatorQuestionScore questionScore : evaluator.getQuestionScores()) {
					if (questionScore.getScore() != null) {
						scoresByQuestion.computeIfAbsent(questionScore.getQuestionId(), ignored -> new ArrayList<>())
								.add(questionScore.getScore());
					}
				}
			}
			Map<Long, BigDecimal> averages = new HashMap<>();
			scoresByQuestion.forEach((questionId, scores) -> averages.put(questionId,
					scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
							.divide(BigDecimal.valueOf(scores.size()), 12, RoundingMode.HALF_UP)));
			averagesByEmployee.put(appraisee.getEmployeeId(), averages);
		}
		return averagesByEmployee;
	}

	private boolean hasQuestionAveragesForEveryQuestion(Feedback360ReportDTO report,
			Map<Long, Map<Long, BigDecimal>> questionAverages, Long employeeId) {
		Map<Long, BigDecimal> averages = questionAverages.get(employeeId);
		return averages != null && !report.getQuestions().isEmpty()
				&& report.getQuestions().stream()
						.allMatch(question -> averages.get(question.getQuestionId()) != null);
	}

	private PercentileThresholds getPercentileThresholds() {
		BigDecimal lower = configuredPercentile("feedback.360.percentile.lower", BigDecimal.valueOf(35));
		BigDecimal median = configuredPercentile("feedback.360.percentile.median", BigDecimal.valueOf(50));
		BigDecimal upper = configuredPercentile("feedback.360.percentile.upper", BigDecimal.valueOf(75));
		if (lower.signum() <= 0 || lower.compareTo(median) >= 0 || median.compareTo(upper) >= 0
				|| upper.compareTo(PERCENT) >= 0) {
			throw new IllegalStateException("Configure 360 percentile thresholds in increasing order between 0 and 100.");
		}
		return new PercentileThresholds(lower, median, upper);
	}

	private BigDecimal configuredPercentile(String key, BigDecimal defaultValue) {
		SystemConfig config = systemConfigRepository.findByConfigKey(key).orElse(null);
		if (config == null) {
			return defaultValue;
		}
		if (!Boolean.TRUE.equals(config.getActive())) {
			throw new IllegalStateException("Activate the 360 percentile threshold " + key + " before scoring.");
		}
		try {
			BigDecimal percentile = new BigDecimal(config.getConfigValue().trim());
			if (percentile.signum() < 0 || percentile.compareTo(PERCENT) > 0) {
				throw new IllegalStateException("The 360 percentile threshold " + key + " must be between 0 and 100.");
			}
			return percentile;
		} catch (NullPointerException | NumberFormatException e) {
			throw new IllegalStateException("The 360 percentile threshold " + key + " is not a valid number.", e);
		}
	}

	private BigDecimal percentileRank(List<BigDecimal> sortedScores, BigDecimal score) {
		if (sortedScores.size() == 1) {
			return BigDecimal.valueOf(50);
		}
		long lowerCount = sortedScores.stream().filter(value -> value.compareTo(score) < 0).count();
		long equalCount = sortedScores.stream().filter(value -> value.compareTo(score) == 0).count();
		BigDecimal averageRank = BigDecimal.valueOf(lowerCount)
				.add(BigDecimal.valueOf(equalCount - 1).divide(BigDecimal.valueOf(2), 8, RoundingMode.HALF_UP));
		return averageRank.multiply(PERCENT)
				.divide(BigDecimal.valueOf((long) sortedScores.size() - 1L), 8, RoundingMode.HALF_UP);
	}

	private BigDecimal scoreAtPercentile(List<BigDecimal> sortedScores, BigDecimal percentile) {
		int lastIndex = sortedScores.size() - 1;
		BigDecimal position = percentile.multiply(BigDecimal.valueOf(lastIndex))
				.divide(PERCENT, 12, RoundingMode.HALF_UP);
		int lowerIndex = position.intValue();
		int upperIndex = Math.min(lowerIndex + 1, lastIndex);
		BigDecimal fraction = position.subtract(BigDecimal.valueOf(lowerIndex));
		BigDecimal lowerScore = sortedScores.get(lowerIndex);
		BigDecimal upperScore = sortedScores.get(upperIndex);
		return lowerScore.add(upperScore.subtract(lowerScore).multiply(fraction));
	}

	private BigDecimal quartileRating(BigDecimal score, QuestionPercentileCutoffs cutoffs) {
		if (score.compareTo(cutoffs.p35()) <= 0) {
			return BigDecimal.valueOf(4);
		}
		if (score.compareTo(cutoffs.p50()) <= 0) {
			return BigDecimal.valueOf(3);
		}
		if (score.compareTo(cutoffs.p75()) <= 0) {
			return BigDecimal.valueOf(2);
		}
		if (score.compareTo(cutoffs.p100()) <= 0) {
			return BigDecimal.ONE;
		}
		throw new IllegalStateException("The employee's 360 question score is outside the comparison group.");
	}

	private record PercentileThresholds(BigDecimal lower, BigDecimal median, BigDecimal upper) {
	}

	private record QuestionPercentileCutoffs(BigDecimal p35, BigDecimal p50, BigDecimal p75, BigDecimal p100) {
	}

	private record QuestionResponseStatistics(
			int validResponseCount,
			int topBoxResponseCount,
			BigDecimal topBoxPercentage) {
	}

	private QuestionResponseStatistics questionResponseStatistics(
			Feedback360ReportDTO.AppraiseeResult appraisee,
			Long questionId,
			Feedback360ScoreMapping scoreMapping) {
		List<BigDecimal> scores = appraisee.getEvaluatorScores().stream()
				.flatMap(evaluator -> evaluator.getQuestionScores().stream())
				.filter(score -> questionId.equals(score.getQuestionId()))
				.map(Feedback360ReportDTO.EvaluatorQuestionScore::getScore)
				.filter(Objects::nonNull)
				.toList();
		int topBoxCount = (int) scores.stream()
				.filter(scoreMapping::isTopBoxScore)
				.count();
		BigDecimal topBoxPercentage = scores.isEmpty() ? null
				: BigDecimal.valueOf(topBoxCount).multiply(PERCENT)
						.divide(BigDecimal.valueOf(scores.size()), 2, RoundingMode.HALF_UP);
		return new QuestionResponseStatistics(scores.size(), topBoxCount, topBoxPercentage);
	}

	private Feedback360ReportDTO.AppraiseeResult createAppraiseeResult(Employee employee, List<Feedback> responses,
			int responseCount, int selfResponseCount, List<FeedbackRequestQuestion> questions,
			Map<Long, FeedbackRequestQuestion> questionsById, BigDecimal maximumRating) {
		List<Feedback> externalResponses = responses.stream().filter(response -> !isSelf(response, employee.getId()))
				.sorted(Comparator.comparing(Feedback::getId)).toList();
		List<Feedback> selfResponses = responses.stream().filter(response -> isSelf(response, employee.getId()))
				.sorted(Comparator.comparing(Feedback::getId)).toList();
		List<Feedback360ReportDTO.EvaluatorResult> evaluatorResults = new ArrayList<>();
		for (int index = 0; index < externalResponses.size(); index++) {
			evaluatorResults.add(createEvaluatorResult(externalResponses.get(index), index + 1, questions,
					questionsById, maximumRating));
		}
		Feedback360ReportDTO.EvaluatorResult selfResult = selfResponses.isEmpty() ? null
				: createEvaluatorResult(selfResponses.get(0), 0, questions, questionsById, maximumRating);

		Feedback360ReportDTO.AppraiseeResult result = new Feedback360ReportDTO.AppraiseeResult();
		result.setEmployeeId(employee.getId());
		result.setEmployeeName(employee.getEmployeeName());
		result.setResponseCount(responseCount);
		result.setSelfResponseCount(selfResponseCount);
		result.setEvaluatorScores(evaluatorResults);
		result.setSelfQuestionScores(selfResult == null ? questions.stream().map(question -> {
			Feedback360ReportDTO.QuestionScore score = new Feedback360ReportDTO.QuestionScore();
			score.setQuestionId(question.getQuestionId());
			return score;
		}).toList() : selfResult.getQuestionScores().stream().map(questionScore -> {
			Feedback360ReportDTO.QuestionScore score = new Feedback360ReportDTO.QuestionScore();
			score.setQuestionId(questionScore.getQuestionId());
			score.setScore(questionScore.getScore());
			score.setComment(questionScore.getComment());
			return score;
		}).toList());
		if (selfResult != null) {
			result.setSelfTotalScore(selfResult.getTotalScore());
			result.setSelfAverageScore(selfResult.getAverageScore());
			result.setSelfPercentageScore(selfResult.getPercentageScore());
		}
		return result;
	}

	private Feedback360ReportDTO.EvaluatorResult createEvaluatorResult(Feedback feedback, int evaluatorNumber,
			List<FeedbackRequestQuestion> questions, Map<Long, FeedbackRequestQuestion> questionsById,
			BigDecimal maximumRating) {
		List<FeedbackAnswer> answers = feedbackAnswerRepository.findByFeedbackIdIn(List.of(feedback.getId()));
		Map<Long, FeedbackAnswer> answersByQuestionId = new HashMap<>();
		answers.forEach(answer -> {
			Long questionId = answer.getQuestion().getId();
			answersByQuestionId.put(questionId, answer);
			FeedbackQuestion question = answer.getQuestion();
			questionsById.putIfAbsent(questionId, snapshot(question));
		});
		List<Feedback360ReportDTO.EvaluatorQuestionScore> scores = questions.stream().map(question -> {
			FeedbackAnswer answer = answersByQuestionId.get(question.getQuestionId());
			Feedback360ReportDTO.EvaluatorQuestionScore score = new Feedback360ReportDTO.EvaluatorQuestionScore();
			score.setQuestionId(question.getQuestionId());
			score.setScore(answer == null ? null : answer.getScore());
			score.setComment(answer == null ? null : answer.getComment());
			return score;
		}).toList();
		List<BigDecimal> submittedScores = answers.stream().map(FeedbackAnswer::getScore)
				.filter(Objects::nonNull).toList();
		Feedback360ReportDTO.EvaluatorResult result = new Feedback360ReportDTO.EvaluatorResult();
		result.setLabel(evaluatorNumber == 0 ? "Self-assessment" : "Evaluator " + evaluatorNumber);
		result.setQuestionScores(scores);
		result.setTotalScore(total(submittedScores));
		result.setAverageScore(average(submittedScores));
		result.setPercentageScore(percentage(answers, maximumRating));
		return result;
	}

	private boolean isSelf(Feedback response, FeedbackRequest request) {
		return isSelf(response, request.getEmployeeId());
	}

	private boolean isSelf(Feedback response, Long employeeId) {
		return Objects.equals(response.getReviewerId(), employeeId)
				|| "SELF".equalsIgnoreCase(response.getFeedbackSource());
	}

	private FeedbackRequestQuestion snapshot(FeedbackQuestion question) {
		FeedbackRequestQuestion snapshot = new FeedbackRequestQuestion();
		snapshot.setQuestionId(question.getId());
		snapshot.setQuestionText(question.getQuestionText());
		snapshot.setCategory(question.getCategory());
		snapshot.setDisplayOrder(question.getDisplayOrder());
		return snapshot;
	}

	private BigDecimal total(List<BigDecimal> scores) {
		return scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
	}

	private BigDecimal average(List<BigDecimal> scores) {
		return scores.isEmpty() ? null
				: total(scores).divide(BigDecimal.valueOf(scores.size()), 2, RoundingMode.HALF_UP);
	}

	private BigDecimal percentage(List<FeedbackAnswer> answers, BigDecimal maximumRating) {
		List<FeedbackAnswer> scoredAnswers = answers.stream()
				.filter(answer -> answer.getScore() != null).toList();
		if (scoredAnswers.isEmpty()) {
			return null;
		}
		BigDecimal maximumPossible = maximumRating.multiply(BigDecimal.valueOf(scoredAnswers.size()));
		return total(scoredAnswers.stream().map(FeedbackAnswer::getScore).toList())
				.multiply(PERCENT).divide(maximumPossible, 2, RoundingMode.HALF_UP);
	}

	private boolean isAnnualCycleContext(String contextType) {
		return "PERFORMANCE_CYCLE".equalsIgnoreCase(contextType)
				|| "FEEDBACK_CYCLE".equalsIgnoreCase(contextType);
	}

	private AnnualCycleInfo getAnnualCycleInfo(String contextType, Long cycleId) {
		if ("PERFORMANCE_CYCLE".equalsIgnoreCase(contextType)) {
			PerformanceCycle cycle = performanceCycleRepository.findById(cycleId)
					.orElseThrow(() -> new IllegalStateException("Annual performance cycle not found."));
			return new AnnualCycleInfo(cycle.getCycleName(), cycle.getPerformanceYear(), cycle.getAnnual360Status());
		}
		if ("FEEDBACK_CYCLE".equalsIgnoreCase(contextType)) {
			FeedbackCycle cycle = feedbackCycleRepository.findById(cycleId)
					.orElseThrow(() -> new IllegalStateException("Legacy 360 feedback cycle not found."));
			return new AnnualCycleInfo(cycle.getCycleName(), cycle.getCycleYear(), cycle.getStatus());
		}
		throw new IllegalStateException("This 360 assignment is not linked to an annual performance cycle.");
	}

	private boolean isApprovedRequestCycle(FeedbackRequest request) {
		if ("PERFORMANCE_CYCLE".equalsIgnoreCase(request.getContextType())) {
			return performanceCycleRepository.findById(request.getContextId())
					.map(cycle -> isApproved(cycle.getAnnual360Status())).orElse(false);
		}
		return feedbackCycleRepository.findById(request.getContextId())
				.map(cycle -> isApproved(cycle.getStatus())).orElse(false);
	}

	private boolean isApproved(String status) {
		return "RESULTS_APPROVED".equalsIgnoreCase(status) || "ARCHIVED".equalsIgnoreCase(status);
	}

	private record AnnualCycleInfo(String name, Integer year, String status) {
	}
}
