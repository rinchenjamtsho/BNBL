package com.pms.system.feedback.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.pms.dto.Feedback360ReportDTO;
import com.pms.system.pms.entity.Feedback;
import com.pms.system.pms.entity.FeedbackAnswer;
import com.pms.system.pms.entity.FeedbackQuestion;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.FeedbackRequestQuestion;
import com.pms.system.pms.entity.FeedbackCycle;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.FeedbackAnswerRepository;
import com.pms.system.pms.repository.FeedbackQuestionRepository;
import com.pms.system.pms.repository.FeedbackRequestQuestionRepository;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.FeedbackCycleRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class Feedback360ReportService {

	private final FeedbackRequestRepository feedbackRequestRepository;
	private final FeedbackRepository feedbackRepository;
	private final FeedbackAnswerRepository feedbackAnswerRepository;
	private final FeedbackQuestionRepository feedbackQuestionRepository;
	private final FeedbackRequestQuestionRepository feedbackRequestQuestionRepository;
	private final FeedbackCycleRepository feedbackCycleRepository;
	private final EmployeeRepository employeeRepository;

	public Feedback360ReportDTO getReport(Long requestId) {
		FeedbackRequest selectedRequest = feedbackRequestRepository.findById(requestId)
				.filter(request -> "360".equalsIgnoreCase(request.getFeedbackType()))
				.orElseThrow(() -> new IllegalArgumentException("360 feedback assignment not found."));
		if (!"FEEDBACK_CYCLE".equalsIgnoreCase(selectedRequest.getContextType())
				|| selectedRequest.getContextId() == null) {
			throw new IllegalStateException("This 360 assignment is not linked to an independent annual feedback cycle.");
		}
		Long cycleId = selectedRequest.getContextId();
		List<FeedbackRequest> cycleRequests = feedbackRequestRepository
				.findByContextTypeAndContextIdAndFeedbackType("FEEDBACK_CYCLE", cycleId, "360");

		Map<Long, Map<Long, List<Integer>>> scores = new HashMap<>();
		Map<Long, Map<Long, List<Integer>>> selfScores = new HashMap<>();
		Map<Long, Map<Long, Map<Long, Integer>>> evaluatorScores = new HashMap<>();
		Map<Long, List<Long>> evaluatorIdsByEmployee = new HashMap<>();
		Map<Long, Integer> responseCounts = new HashMap<>();
		Map<Long, Integer> selfResponseCounts = new HashMap<>();
		Map<Long, FeedbackRequestQuestion> questionsById = new HashMap<>();
		for (FeedbackRequest request : cycleRequests) {
			List<FeedbackRequestQuestion> assignedQuestions = feedbackRequestQuestionRepository
					.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(request.getId());
			if (assignedQuestions.isEmpty()) {
				feedbackQuestionRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc().forEach(question -> {
					FeedbackRequestQuestion legacySnapshot = new FeedbackRequestQuestion();
					legacySnapshot.setQuestionId(question.getId());
					legacySnapshot.setQuestionText(question.getQuestionText());
					legacySnapshot.setCategory(question.getCategory());
					legacySnapshot.setDisplayOrder(question.getDisplayOrder());
					questionsById.putIfAbsent(question.getId(), legacySnapshot);
				});
			} else {
				assignedQuestions.forEach(question -> questionsById.putIfAbsent(question.getQuestionId(), question));
			}
			List<Feedback> responses = feedbackRepository.findByFeedbackRequestId(request.getId());
			List<Feedback> generalResponses = responses.stream()
					.filter(response -> !Objects.equals(response.getReviewerId(), request.getEmployeeId()))
					.filter(response -> !"SELF".equalsIgnoreCase(response.getFeedbackSource()))
					.toList();
			List<Feedback> selfResponses = responses.stream()
					.filter(response -> Objects.equals(response.getReviewerId(), request.getEmployeeId())
							|| "SELF".equalsIgnoreCase(response.getFeedbackSource()))
					.toList();
			responseCounts.put(request.getEmployeeId(), generalResponses.size());
			selfResponseCounts.put(request.getEmployeeId(), selfResponses.size());
			List<Feedback> orderedGeneralResponses = generalResponses.stream()
					.sorted(Comparator.comparing(Feedback::getId)).toList();
			evaluatorIdsByEmployee.computeIfAbsent(request.getEmployeeId(), ignored -> new ArrayList<>())
					.addAll(orderedGeneralResponses.stream().map(Feedback::getId).toList());
			List<Feedback> allResponses = new ArrayList<>(orderedGeneralResponses);
			allResponses.addAll(selfResponses);
			List<FeedbackAnswer> answers = allResponses.isEmpty() ? List.of()
					: feedbackAnswerRepository.findByFeedbackIdIn(
							allResponses.stream().map(Feedback::getId).toList());
			Map<Long, List<Integer>> questionScores = scores.computeIfAbsent(request.getEmployeeId(), ignored -> new HashMap<>());
			Map<Long, List<Integer>> employeeSelfScores = selfScores.computeIfAbsent(request.getEmployeeId(),
					ignored -> new HashMap<>());
			for (FeedbackAnswer answer : answers) {
				Long questionId = answer.getQuestion().getId();
				if (!questionsById.containsKey(questionId)) {
					FeedbackQuestion legacyQuestion = answer.getQuestion();
					FeedbackRequestQuestion legacySnapshot = new FeedbackRequestQuestion();
					legacySnapshot.setQuestionId(questionId);
					legacySnapshot.setQuestionText(legacyQuestion.getQuestionText());
					legacySnapshot.setCategory(legacyQuestion.getCategory());
					legacySnapshot.setDisplayOrder(legacyQuestion.getDisplayOrder());
					questionsById.put(questionId, legacySnapshot);
				}
				boolean isSelf = Objects.equals(answer.getFeedback().getReviewerId(), request.getEmployeeId())
						|| "SELF".equalsIgnoreCase(answer.getFeedback().getFeedbackSource());
				Map<Long, List<Integer>> targetScores = isSelf ? employeeSelfScores : questionScores;
				targetScores.computeIfAbsent(questionId, ignored -> new ArrayList<>()).add(answer.getScore());
				if (!isSelf) {
					evaluatorScores.computeIfAbsent(request.getEmployeeId(), ignored -> new HashMap<>())
							.computeIfAbsent(answer.getFeedback().getId(), ignored -> new HashMap<>())
							.put(questionId, answer.getScore());
				}
			}
		}
		List<FeedbackRequestQuestion> questions = questionsById.values().stream()
				.sorted(Comparator.comparing(FeedbackRequestQuestion::getDisplayOrder)
						.thenComparing(FeedbackRequestQuestion::getQuestionId))
				.toList();

		Feedback360ReportDTO report = new Feedback360ReportDTO();
		FeedbackCycle cycle = feedbackCycleRepository.findById(cycleId)
				.orElseThrow(() -> new IllegalStateException("360 feedback cycle not found."));
		report.setCycleName(cycle.getCycleName() + " (" + cycle.getCycleYear() + ")");
		Map<Long, Double> percentiles35 = new HashMap<>();
		Map<Long, Double> percentiles50 = new HashMap<>();
		Map<Long, Double> percentiles75 = new HashMap<>();
		Map<Long, Double> percentiles100 = new HashMap<>();
		for (FeedbackRequestQuestion question : questions) {
			List<Double> averages = scores.values().stream()
					.map(perEmployee -> average(perEmployee.get(question.getQuestionId())))
					.filter(Objects::nonNull).sorted().toList();
			percentiles35.put(question.getQuestionId(), percentile(averages, 0.35));
			percentiles50.put(question.getQuestionId(), percentile(averages, 0.50));
			percentiles75.put(question.getQuestionId(), percentile(averages, 0.75));
			percentiles100.put(question.getQuestionId(), percentile(averages, 1.0));
		}

		report.setQuestions(questions.stream().map(question -> {
			Feedback360ReportDTO.QuestionResult result = new Feedback360ReportDTO.QuestionResult();
			result.setQuestionId(question.getQuestionId());
			result.setQuestionText(question.getQuestionText());
			result.setCategory(question.getCategory());
			result.setPercentile35(percentiles35.get(question.getQuestionId()));
			result.setPercentile50(percentiles50.get(question.getQuestionId()));
			result.setPercentile75(percentiles75.get(question.getQuestionId()));
			result.setPercentile100(percentiles100.get(question.getQuestionId()));
			return result;
		}).toList());

		report.setAppraisees(cycleRequests.stream()
				.map(FeedbackRequest::getEmployeeId).distinct()
				.map(employeeId -> employeeRepository.findById(employeeId).orElse(null))
				.filter(Objects::nonNull)
				.map(employee -> {
					Map<Long, List<Integer>> employeeScores = scores.getOrDefault(employee.getId(), Map.of());
					List<Feedback360ReportDTO.QuestionScore> questionScores = questions.stream().map(question -> {
						Double average = average(employeeScores.get(question.getQuestionId()));
						Feedback360ReportDTO.QuestionScore score = new Feedback360ReportDTO.QuestionScore();
						score.setQuestionId(question.getQuestionId());
						score.setAverageScore(average);
						score.setRating(rating(average, percentiles35.get(question.getQuestionId()),
								percentiles50.get(question.getQuestionId()), percentiles75.get(question.getQuestionId())));
						return score;
					}).toList();
					Map<Long, List<Integer>> employeeSelfScores = selfScores.getOrDefault(employee.getId(), Map.of());
					List<Feedback360ReportDTO.QuestionScore> selfQuestionScores = questions.stream().map(question -> {
						Feedback360ReportDTO.QuestionScore score = new Feedback360ReportDTO.QuestionScore();
						score.setQuestionId(question.getQuestionId());
						score.setAverageScore(average(employeeSelfScores.get(question.getQuestionId())));
						return score;
					}).toList();
					Map<Long, Map<Long, Integer>> employeeEvaluatorScores = evaluatorScores
							.getOrDefault(employee.getId(), Map.of());
					List<Long> evaluatorIds = evaluatorIdsByEmployee.getOrDefault(employee.getId(), List.of());
					List<Feedback360ReportDTO.EvaluatorResult> evaluatorResults = new ArrayList<>();
					for (int evaluatorIndex = 0; evaluatorIndex < evaluatorIds.size(); evaluatorIndex++) {
						Long evaluatorId = evaluatorIds.get(evaluatorIndex);
						Map<Long, Integer> evaluatorQuestionScores = employeeEvaluatorScores
								.getOrDefault(evaluatorId, Map.of());
						Feedback360ReportDTO.EvaluatorResult evaluatorResult =
								new Feedback360ReportDTO.EvaluatorResult();
						evaluatorResult.setLabel("Evaluator " + (evaluatorIndex + 1));
						evaluatorResult.setQuestionScores(questions.stream().map(question -> {
							Feedback360ReportDTO.EvaluatorQuestionScore score =
									new Feedback360ReportDTO.EvaluatorQuestionScore();
							score.setQuestionId(question.getQuestionId());
							score.setScore(evaluatorQuestionScores.get(question.getQuestionId()));
							return score;
						}).toList());
						evaluatorResults.add(evaluatorResult);
					}
					List<Integer> ratings = questionScores.stream().map(Feedback360ReportDTO.QuestionScore::getRating)
							.filter(Objects::nonNull).toList();
					Feedback360ReportDTO.AppraiseeResult result = new Feedback360ReportDTO.AppraiseeResult();
					result.setEmployeeId(employee.getId());
					result.setEmployeeName(employee.getEmployeeName());
					result.setResponseCount(responseCounts.getOrDefault(employee.getId(), 0));
					result.setSelfResponseCount(selfResponseCounts.getOrDefault(employee.getId(), 0));
					result.setSelfAverageScore(employeeSelfScores.values().stream().flatMap(List::stream)
							.mapToInt(Integer::intValue).average().stream().boxed().findFirst().orElse(null));
					result.setQuestionScores(questionScores);
					result.setSelfQuestionScores(selfQuestionScores);
					result.setEvaluatorScores(evaluatorResults);
					result.setPmsRating(!ratings.isEmpty()
							? ratings.stream().mapToInt(Integer::intValue).average().orElseThrow() : null);
					return result;
				})
				.sorted(Comparator.comparing(Feedback360ReportDTO.AppraiseeResult::getEmployeeName,
						String.CASE_INSENSITIVE_ORDER))
				.toList());
		return report;
	}

	static Double percentile(List<Double> sortedValues, double percentile) {
		if (sortedValues.isEmpty()) {
			return null;
		}
		double position = (sortedValues.size() - 1) * percentile;
		int lowerIndex = (int) Math.floor(position);
		int upperIndex = (int) Math.ceil(position);
		if (lowerIndex == upperIndex) {
			return sortedValues.get(lowerIndex);
		}
		double fraction = position - lowerIndex;
		return sortedValues.get(lowerIndex) + fraction * (sortedValues.get(upperIndex) - sortedValues.get(lowerIndex));
	}

	private static Double average(List<Integer> values) {
		return values == null || values.isEmpty() ? null
				: values.stream().mapToInt(Integer::intValue).average().orElseThrow();
	}

	static Integer rating(Double average, Double percentile35, Double percentile50, Double percentile75) {
		if (average == null || percentile35 == null || percentile50 == null || percentile75 == null) {
			return null;
		}
		if (average >= percentile75) {
			return 4;
		}
		if (average >= percentile50) {
			return 3;
		}
		if (average >= percentile35) {
			return 2;
		}
		return 1;
	}
}
