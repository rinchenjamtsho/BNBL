package com.pms.system.feedback.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.dto.FeedbackQuestionDTO;
import com.pms.system.pms.entity.FeedbackQuestion;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.FeedbackRequestQuestion;
import com.pms.system.enums.FeedbackAppraiseeRole;
import com.pms.system.enums.FeedbackQuestionCategory;
import com.pms.system.enums.FeedbackRespondentType;
import com.pms.system.pms.repository.FeedbackAnswerRepository;
import com.pms.system.pms.repository.FeedbackQuestionRepository;
import com.pms.system.pms.repository.FeedbackRequestQuestionRepository;
import com.pms.system.pms.repository.FeedbackRequestReviewerRepository;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class FeedbackQuestionService {

	private final FeedbackQuestionRepository questionRepository;
	private final FeedbackAnswerRepository answerRepository;
	private final FeedbackRequestQuestionRepository requestQuestionRepository;
	private final FeedbackRequestReviewerRepository reviewerRepository;
	private final FeedbackRequestRepository feedbackRequestRepository;
	private final FeedbackRepository feedbackRepository;
	private final EmployeeRepository employeeRepository;

	@Transactional(readOnly = true)
	public List<FeedbackQuestionDTO> getAllQuestions() {
		return questionRepository.findAllByOrderByDisplayOrderAscIdAsc().stream()
				.map(this::toDTO).toList();
	}

	@Transactional(readOnly = true)
	public List<FeedbackQuestionDTO> getActiveQuestions() {
		return questionRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc().stream()
				.map(this::toDTO).toList();
	}

	@Transactional
	public List<FeedbackQuestionDTO> getQuestionsForRequest(Long requestId) {
		return getQuestionsForRequest(requestId, null);
	}

	@Transactional
	public List<FeedbackQuestionDTO> getQuestionsForRequest(Long requestId, Long reviewerId) {
		FeedbackRequest request = feedbackRequestRepository.findById(requestId)
				.orElseThrow(() -> new IllegalArgumentException("Feedback request not found."));
		FeedbackRespondentType respondentType = reviewerId == null
				? null : getRespondentType(request, reviewerId);
		List<FeedbackRequestQuestion> assignedQuestions = requestQuestionRepository
				.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(requestId);
		if (assignedQuestions.isEmpty()) {
			assignedQuestions = snapshotQuestions(request);
		}
		if (respondentType != null) {
			FeedbackRespondentType requestedType = respondentType;
			assignedQuestions = assignedQuestions.stream()
					.filter(question -> questionAppliesTo(question, requestedType)).toList();
		}
		if (assignedQuestions.isEmpty()) {
			throw new IllegalStateException("No 360 questionnaire questions are configured for this respondent. Contact HR.");
		}
		return assignedQuestions.stream().map(this::toDTO).toList();
	}

	public void snapshotQuestionsForRequests(List<FeedbackRequest> requests) {
		List<FeedbackQuestion> activeQuestions = questionRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc();
		List<RequestQuestionSet> pendingSnapshots = new java.util.ArrayList<>();
		for (FeedbackRequest request : requests) {
			if (!requestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(request.getId()).isEmpty()) {
				continue;
			}
			List<FeedbackQuestion> questions = questionsForRequest(activeQuestions, getAppraiseeRole(request));
			pendingSnapshots.add(new RequestQuestionSet(request, questions));
		}
		for (RequestQuestionSet pending : pendingSnapshots) {
			saveQuestionSnapshots(pending.request(), pending.questions());
		}
	}

	private List<FeedbackRequestQuestion> snapshotQuestions(FeedbackRequest request) {
		List<FeedbackQuestion> questions = questionRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc();
		List<FeedbackQuestion> requestQuestions = questionsForRequest(questions, getAppraiseeRole(request));
		return saveQuestionSnapshots(request, requestQuestions);
	}

	private List<FeedbackQuestion> questionsForRequest(
			List<FeedbackQuestion> questions, FeedbackAppraiseeRole appraiseeRole) {
		List<FeedbackQuestion> roleQuestions = questions.stream()
				.filter(question -> {
					String savedRole = question.getAppraiseeRole();
					if (savedRole == null) {
						return true;
					}
					return FeedbackAppraiseeRole.fromStoredValue(savedRole)
							.map(questionRole -> questionRole == FeedbackAppraiseeRole.SHARED
									|| questionRole == appraiseeRole)
							.orElse(false);
				})
				.toList();
		boolean hasSelfQuestions = roleQuestions.stream()
				.anyMatch(question -> respondentType(question) != FeedbackRespondentType.NOMINEE);
		boolean hasNomineeQuestions = roleQuestions.stream()
				.anyMatch(question -> respondentType(question) != FeedbackRespondentType.SELF);
		if (!hasSelfQuestions || !hasNomineeQuestions) {
			throw new IllegalStateException("Configure and activate questionnaire questions for both self ratings "
					+ "and nominees in " + appraiseeRole.getDisplayName() + " before opening the cycle.");
		}
		return roleQuestions;
	}

	private FeedbackAppraiseeRole getAppraiseeRole(FeedbackRequest request) {
		return employeeRepository.findById(request.getEmployeeId())
				.flatMap(employee -> FeedbackAppraiseeRole
						.fromDesignation(employee.getDesignationCode(), employee.getPositionJobTitle()))
				.orElseThrow(() -> new IllegalStateException("Set the appraisee designation to CEO, Director, Chief, "
						+ "or Branch Manager before assigning questionnaire questions."));
	}

	private List<FeedbackRequestQuestion> saveQuestionSnapshots(FeedbackRequest request, List<FeedbackQuestion> questions) {
		List<FeedbackRequestQuestion> snapshots = questions.stream().map(question -> {
			FeedbackRequestQuestion snapshot = new FeedbackRequestQuestion();
			snapshot.setFeedbackRequestId(request.getId());
			snapshot.setQuestionId(question.getId());
			snapshot.setQuestionText(question.getQuestionText());
			snapshot.setCategory(question.getCategory());
			snapshot.setRespondentType(respondentType(question).name());
			snapshot.setDisplayOrder(question.getDisplayOrder());
			return snapshot;
		}).toList();
		return requestQuestionRepository.saveAll(snapshots);
	}

	private FeedbackRespondentType getRespondentType(FeedbackRequest request, Long reviewerId) {
		return reviewerRepository.findByFeedbackRequestId(request.getId()).stream()
				.filter(assignment -> assignment.getReviewerId().equals(reviewerId))
				.findFirst()
				.map(assignment -> "SELF".equalsIgnoreCase(assignment.getReviewerType())
						|| assignment.getReviewerId().equals(request.getEmployeeId())
								? FeedbackRespondentType.SELF : FeedbackRespondentType.NOMINEE)
				.orElseThrow(() -> new IllegalStateException(
						"The reviewer is not assigned to this 360 questionnaire."));
	}

	private boolean questionAppliesTo(
			FeedbackRequestQuestion question, FeedbackRespondentType requestedType) {
		FeedbackRespondentType questionType = FeedbackRespondentType.fromStoredValue(question.getRespondentType())
				.orElseThrow(() -> new IllegalStateException(
						"The saved questionnaire contains an invalid respondent type. Contact HR."));
		return questionType.appliesTo(requestedType);
	}

	private FeedbackRespondentType respondentType(FeedbackQuestion question) {
		String savedType = question.getRespondentType();
		if (savedType == null || savedType.isBlank()) {
			return FeedbackRespondentType.BOTH;
		}
		return FeedbackRespondentType.fromStoredValue(savedType)
				.orElseThrow(() -> new IllegalStateException(
						"Question " + question.getId() + " has an invalid respondent type."));
	}

	@Transactional(readOnly = true)
	public FeedbackQuestionDTO getQuestion(Long id) {
		return toDTO(questionRepository.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("Feedback question not found.")));
	}

	public void saveQuestion(FeedbackQuestionDTO dto) {
		ensureNoInProgressResponses();
		if (dto.getQuestionText() == null || dto.getQuestionText().isBlank()) {
			throw new IllegalArgumentException("Enter a feedback question.");
		}
		if (dto.getQuestionText().length() > 1000) {
			throw new IllegalArgumentException("Feedback questions cannot exceed 1000 characters.");
		}
		FeedbackQuestion question = dto.getId() == null ? new FeedbackQuestion()
				: questionRepository.findById(dto.getId())
						.orElseThrow(() -> new IllegalArgumentException("Feedback question not found."));
		if (dto.getId() != null && answerRepository.existsByQuestionId(dto.getId())) {
			throw new IllegalStateException("A question with submitted answers cannot be edited.");
		}
		question.setQuestionText(dto.getQuestionText().trim());
		String category = dto.getCategory() == null || dto.getCategory().isBlank()
				? null : FeedbackQuestionCategory.fromStoredValue(dto.getCategory())
						.map(FeedbackQuestionCategory::getDisplayName)
						.orElseThrow(() -> new IllegalArgumentException(
								"Select a valid question category."));
		question.setCategory(category);
		if (!FeedbackAppraiseeRole.contains(dto.getAppraiseeRole())) {
			throw new IllegalArgumentException("Select Group A, Group B, or Shared across all groups.");
		}
		question.setAppraiseeRole(dto.getAppraiseeRole());
		String respondentType = dto.getRespondentType() == null || dto.getRespondentType().isBlank()
				? FeedbackRespondentType.BOTH.name() : dto.getRespondentType();
		if (!FeedbackRespondentType.contains(respondentType)) {
			throw new IllegalArgumentException("Select self rating, nominee rating, or both.");
		}
		question.setRespondentType(respondentType);
		question.setDisplayOrder(dto.getDisplayOrder() == null ? 0 : dto.getDisplayOrder());
		question.setActive(dto.getActive() == null || dto.getActive());
		questionRepository.save(question);
	}

	public void setActive(Long id, boolean active) {
		ensureNoInProgressResponses();
		FeedbackQuestion question = questionRepository.findById(id)
				.orElseThrow(() -> new IllegalArgumentException("Feedback question not found."));
		question.setActive(active);
		questionRepository.save(question);
	}

	private void ensureNoInProgressResponses() {
		boolean responseInProgress = feedbackRequestRepository
				.findByFeedbackTypeOrderByCreatedAtDesc("360").stream()
				.filter(request -> "PENDING".equalsIgnoreCase(request.getStatus()))
				.anyMatch(request -> feedbackRepository.existsByFeedbackRequestId(request.getId()));
		if (responseInProgress) {
			throw new IllegalStateException(
					"The 360 questionnaire is locked while an assignment with submitted responses is still open.");
		}
	}

	private FeedbackQuestionDTO toDTO(FeedbackRequestQuestion snapshot) {
		FeedbackQuestionDTO dto = new FeedbackQuestionDTO();
		dto.setId(snapshot.getQuestionId());
		dto.setQuestionText(snapshot.getQuestionText());
		dto.setCategory(snapshot.getCategory());
		dto.setAppraiseeRole(null);
		dto.setRespondentType(FeedbackRespondentType.fromStoredValue(snapshot.getRespondentType())
				.map(Enum::name).orElse(FeedbackRespondentType.BOTH.name()));
		dto.setDisplayOrder(snapshot.getDisplayOrder());
		dto.setActive(true);
		return dto;
	}

	private FeedbackQuestionDTO toDTO(FeedbackQuestion question) {
		FeedbackQuestionDTO dto = new FeedbackQuestionDTO();
		dto.setId(question.getId());
		dto.setQuestionText(question.getQuestionText());
		dto.setCategory(question.getCategory());
		dto.setAppraiseeRole(question.getAppraiseeRole() == null
				? FeedbackAppraiseeRole.SHARED.name()
				: FeedbackAppraiseeRole.fromStoredValue(question.getAppraiseeRole())
						.map(Enum::name).orElse(question.getAppraiseeRole()));
		dto.setRespondentType(respondentType(question).name());
		dto.setDisplayOrder(question.getDisplayOrder());
		dto.setActive(question.getActive());
		return dto;
	}

	private record RequestQuestionSet(FeedbackRequest request, List<FeedbackQuestion> questions) {
	}
}
