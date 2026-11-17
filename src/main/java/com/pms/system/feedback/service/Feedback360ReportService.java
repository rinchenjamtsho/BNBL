package com.pms.system.feedback.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class Feedback360ReportService {

	private static final BigDecimal PERCENT = BigDecimal.valueOf(100);

	private final FeedbackRequestRepository feedbackRequestRepository;
	private final FeedbackRepository feedbackRepository;
	private final FeedbackAnswerRepository feedbackAnswerRepository;
	private final FeedbackQuestionRepository feedbackQuestionRepository;
	private final FeedbackRequestQuestionRepository feedbackRequestQuestionRepository;
	private final FeedbackCycleRepository feedbackCycleRepository;
	private final EmployeeRepository employeeRepository;
	private final RatingScaleRepository ratingScaleRepository;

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
			responseCounts.put(request.getEmployeeId(), externalResponses.size());
			selfResponseCounts.put(request.getEmployeeId(), selfResponses.size());
			responsesByEmployeeId.computeIfAbsent(request.getEmployeeId(), ignored -> new ArrayList<>())
					.addAll(responses);
		}

		List<FeedbackRequestQuestion> questions = questionsById.values().stream()
				.sorted(Comparator.comparing(FeedbackRequestQuestion::getDisplayOrder,
								Comparator.nullsLast(Integer::compareTo))
						.thenComparing(FeedbackRequestQuestion::getQuestionId))
				.toList();
		FeedbackCycle cycle = feedbackCycleRepository.findById(cycleId)
				.orElseThrow(() -> new IllegalStateException("360 feedback cycle not found."));
		BigDecimal maximumRating = ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc().stream()
				.map(RatingScale::getRatingValue)
				.filter(Objects::nonNull)
				.map(BigDecimal::valueOf)
				.max(BigDecimal::compareTo)
				.orElseThrow(() -> new IllegalStateException("Configure an active rating scale to calculate 360 results."));

		Feedback360ReportDTO report = new Feedback360ReportDTO();
		report.setCycleName(cycle.getCycleName() + " (" + cycle.getCycleYear() + ")");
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
		BigDecimal maximumPossible = scoredAnswers.stream()
				.map(answer -> "MANUAL".equalsIgnoreCase(answer.getAnswerChoice())
						? maximumRating : BigDecimal.valueOf(12))
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		return total(scoredAnswers.stream().map(FeedbackAnswer::getScore).toList())
				.multiply(PERCENT).divide(maximumPossible, 2, RoundingMode.HALF_UP);
	}
}
