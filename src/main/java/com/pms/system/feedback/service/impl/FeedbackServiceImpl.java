package com.pms.system.feedback.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.feedback.service.FeedbackService;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.FeedbackDTO;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Feedback;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.FeedbackAnswer;
import com.pms.system.pms.entity.FeedbackQuestion;
import com.pms.system.pms.entity.FeedbackRequestQuestion;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.enums.FeedbackRespondentType;
import com.pms.system.pms.mapper.FeedbackMapper;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.FeedbackAnswerRepository;
import com.pms.system.pms.repository.FeedbackQuestionRepository;
import com.pms.system.pms.repository.FeedbackRequestQuestionRepository;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.FeedbackRequestReviewerRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.pms.repository.SystemConfigRepository;
import com.pms.system.systemconfig.Feedback360ScoreMapping;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class FeedbackServiceImpl implements FeedbackService {

	private final FeedbackRepository feedbackRepository;
	private final FeedbackRequestRepository feedbackRequestRepository;
	private final FeedbackRequestReviewerRepository feedbackRequestReviewerRepository;
	private final FeedbackAnswerRepository feedbackAnswerRepository;
	private final FeedbackQuestionRepository feedbackQuestionRepository;
	private final FeedbackRequestQuestionRepository feedbackRequestQuestionRepository;
	private final RatingScaleRepository ratingScaleRepository;
	private final SystemConfigRepository systemConfigRepository;
	private final NotificationService notificationService;

	private final EmployeeRepository employeeRepository;

	private final FeedbackMapper feedbackMapper;

	@Override
	public FeedbackDTO createFeedback(FeedbackDTO dto) {

		log.info("Creating feedback: {}", dto.getFeedbackCode());

		if (feedbackRepository.existsByFeedbackCode(dto.getFeedbackCode())) {
			throw new RuntimeException("Feedback code already exists: " + dto.getFeedbackCode());
		}

		Feedback feedback = feedbackMapper.toEntity(dto);
		FeedbackRequest request = null;
		if ("360".equalsIgnoreCase(dto.getFeedbackSource()) && dto.getFeedbackRequestId() == null) {
			throw new IllegalArgumentException("360 feedback can only be submitted in response to an assigned request.");
		}
		if (dto.getFeedbackRequestId() != null) {
			request = feedbackRequestRepository.findById(dto.getFeedbackRequestId())
					.orElseThrow(() -> new IllegalArgumentException("Feedback request not found."));
			if (!"PENDING".equalsIgnoreCase(request.getStatus())) {
				throw new IllegalStateException("This feedback request is no longer accepting responses.");
			}
			if (request.getDeadline() != null && request.getDeadline().isBefore(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE))) {
				throw new IllegalStateException("The deadline for this feedback request has passed.");
			}
			if (dto.getReviewerId() == null || !feedbackRequestReviewerRepository
					.existsByFeedbackRequestIdAndReviewerId(request.getId(), dto.getReviewerId())) {
				throw new IllegalStateException("Only an assigned reviewer can respond to this request.");
			}
			if (feedbackRepository.existsByFeedbackRequestIdAndReviewerId(request.getId(), dto.getReviewerId())) {
				throw new IllegalStateException("You have already submitted feedback for this request.");
			}
			if ("360".equalsIgnoreCase(request.getFeedbackType())) {
				validateQuestionnaireAnswers(dto, request.getId(),
						java.util.Objects.equals(dto.getReviewerId(), request.getEmployeeId()));
				feedback.setFeedbackType("360");
				feedback.setFeedbackSource("360");
				feedback.setIsAnonymous(true);
				feedback.setRating(null);
				feedback.setFeedbackContent("Confidential 360 questionnaire response.");
			}
			feedback.setFeedbackRequestId(request.getId());
		}

		if (dto.getEmployeeId() != null) {
			Employee employee = employeeRepository.findById(dto.getEmployeeId())
					.orElseThrow(() -> new RuntimeException("Employee not found with ID: " + dto.getEmployeeId()));
			feedback.setEmployeeId(employee.getId());
		}
		if (request != null && "360".equalsIgnoreCase(request.getFeedbackType())) {
			feedback.setEmployeeId(request.getEmployeeId());
		}

		if (dto.getReviewerId() != null) {
			Employee reviewer = employeeRepository.findById(dto.getReviewerId())
					.orElseThrow(() -> new RuntimeException("Reviewer not found with ID: " + dto.getReviewerId()));
			feedback.setReviewerId(reviewer.getId());
		}

		if (feedback.getIsAnonymous() == null) {
			feedback.setIsAnonymous(false);
		}

		if (feedback.getAcknowledged() == null) {
			feedback.setAcknowledged(false);
		}

		Feedback savedFeedback = feedbackRepository.save(feedback);
		if (request != null && "360".equalsIgnoreCase(request.getFeedbackType())) {
			saveQuestionnaireAnswers(savedFeedback, request.getId(), dto.getQuestionnaireAnswers());
		}
		if (request == null || !"360".equalsIgnoreCase(request.getFeedbackType())) {
			notifyFeedbackRecipient(savedFeedback, dto.getNotificationPriority(), dto.getGoalTitle());
		}
		if (request != null) {
			long assignedReviewerCount = feedbackRequestReviewerRepository.findByFeedbackRequestId(request.getId()).size();
			long submittedReviewerCount = feedbackRepository.findByFeedbackRequestId(request.getId()).stream()
					.map(Feedback::getReviewerId).filter(java.util.Objects::nonNull).distinct().count();
			if (assignedReviewerCount > 0 && submittedReviewerCount >= assignedReviewerCount) {
				request.setStatus("COMPLETED");
				feedbackRequestRepository.save(request);
			}
		}

		log.info("Feedback created successfully. ID: {}", savedFeedback.getId());

		return toDTORespectingAnonymity(savedFeedback);
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getAllFeedback() {
		return feedbackRepository.findAll().stream().map(this::toDTORespectingAnonymity).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public FeedbackDTO getFeedbackById(Long id) {
		Feedback feedback = feedbackRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Feedback not found with ID: " + id));
		return toDTORespectingAnonymity(feedback);
	}

	@Override
	@Transactional(readOnly = true)
	public FeedbackDTO getFeedbackByCode(String feedbackCode) {
		Feedback feedback = feedbackRepository.findByFeedbackCode(feedbackCode)
				.orElseThrow(() -> new RuntimeException("Feedback not found with code: " + feedbackCode));
		return toDTORespectingAnonymity(feedback);
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getByEmployeeId(Long employeeId) {
		return feedbackRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream()
				.map(this::toDTORespectingAnonymity).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getByReviewerId(Long reviewerId) {
		return feedbackRepository.findByReviewerIdOrderByCreatedAtDesc(reviewerId).stream()
				.map(this::toDTORespectingAnonymity).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getByGoalSheetId(Long goalSheetId) {
		return feedbackRepository.findByGoalSheetIdOrderByCreatedAtDesc(goalSheetId).stream()
				.map(this::toDTORespectingAnonymity).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getByGoalId(Long goalId) {
		return feedbackRepository.findByGoalIdOrderByCreatedAtDesc(goalId).stream().map(this::toDTORespectingAnonymity)
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getByFeedbackType(String feedbackType) {
		return feedbackRepository.findByFeedbackTypeOrderByCreatedAtDesc(feedbackType).stream()
				.map(this::toDTORespectingAnonymity).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getByFeedbackSource(String feedbackSource) {
		return feedbackRepository.findByFeedbackSourceOrderByCreatedAtDesc(feedbackSource).stream()
				.map(this::toDTORespectingAnonymity).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getUnacknowledgedFeedback(Long employeeId) {
		return feedbackRepository.findByEmployeeIdAndAcknowledgedFalseOrderByCreatedAtAsc(employeeId).stream()
				.map(this::toDTORespectingAnonymity).toList();
	}

	@Override
	public FeedbackDTO updateFeedback(Long id, FeedbackDTO dto) {
		log.info("Updating feedback ID: {}", id);

		Feedback feedback = feedbackRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Feedback not found with ID: " + id));
		if (feedback.getFeedbackRequestId() != null) {
			FeedbackRequest request = feedbackRequestRepository.findById(feedback.getFeedbackRequestId())
					.orElseThrow(() -> new IllegalStateException("The feedback request for this response no longer exists."));
			if ("360".equalsIgnoreCase(request.getFeedbackType())) {
				throw new IllegalStateException("Submitted 360 responses are immutable to protect evaluator anonymity and appraisal history.");
			}
		}

		if (dto.getFeedbackCode() != null && !dto.getFeedbackCode().equalsIgnoreCase(feedback.getFeedbackCode())) {
			if (feedbackRepository.existsByFeedbackCode(dto.getFeedbackCode())) {
				throw new RuntimeException("Feedback code already exists: " + dto.getFeedbackCode());
			}
		}

		if (dto.getEmployeeId() != null) {
			Employee employee = employeeRepository.findById(dto.getEmployeeId())
					.orElseThrow(() -> new RuntimeException("Employee not found with ID: " + dto.getEmployeeId()));
			feedback.setEmployeeId(employee.getId());
		}

		if (dto.getReviewerId() != null) {
			Employee reviewer = employeeRepository.findById(dto.getReviewerId())
					.orElseThrow(() -> new RuntimeException("Reviewer not found with ID: " + dto.getReviewerId()));
			feedback.setReviewerId(reviewer.getId());
		}

		feedbackMapper.updateEntity(dto, feedback);

		Feedback updatedFeedback = feedbackRepository.save(feedback);

		log.info("Feedback updated successfully. ID: {}", updatedFeedback.getId());

		return toDTORespectingAnonymity(updatedFeedback);
	}

	@Override
	public void acknowledgeFeedback(Long id) {
		log.info("Acknowledging feedback ID: {}", id);

		Feedback feedback = feedbackRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Feedback not found with ID: " + id));

		feedback.setAcknowledged(true);
		feedback.setAcknowledgedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		feedbackRepository.save(feedback);

		log.info("Feedback acknowledged successfully. ID: {}", id);
	}

	@Override
	public void deleteFeedback(Long id) {
		if (!feedbackRepository.existsById(id)) {
			throw new RuntimeException("Feedback not found with ID: " + id);
		}
		throw new IllegalStateException("Feedback records are retained for secure history and cannot be deleted.");
	}

	private FeedbackDTO toDTORespectingAnonymity(Feedback feedback) {
		FeedbackDTO dto = feedbackMapper.toDTO(feedback);
		if (Boolean.TRUE.equals(feedback.getIsAnonymous())) {
			dto.setReviewerId(null);
			dto.setReviewerName(null);
		}
		return dto;
	}

	private void validateQuestionnaireAnswers(FeedbackDTO dto, Long requestId, boolean selfAssessment) {
		FeedbackRespondentType respondentType = selfAssessment
				? FeedbackRespondentType.SELF : FeedbackRespondentType.NOMINEE;
		List<FeedbackRequestQuestion> assignedQuestions = feedbackRequestQuestionRepository
				.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(requestId).stream()
				.filter(question -> FeedbackRespondentType.fromStoredValue(question.getRespondentType())
						.map(questionType -> questionType.appliesTo(respondentType))
						.orElseThrow(() -> new IllegalStateException(
								"The saved questionnaire contains an invalid respondent type. Contact HR.")))
				.toList();
		if (assignedQuestions.isEmpty()) {
			throw new IllegalStateException("No 360 questionnaire questions are assigned to this respondent. Contact HR.");
		}
		List<com.pms.system.pms.dto.FeedbackAnswerDTO> answers = dto.getQuestionnaireAnswers() == null
				? List.of() : dto.getQuestionnaireAnswers();
		if (answers.stream().anyMatch(java.util.Objects::isNull)) {
			throw new IllegalArgumentException("Answer every assigned questionnaire question before submitting.");
		}
		java.util.Map<Long, com.pms.system.pms.dto.FeedbackAnswerDTO> answersByQuestion = answers.stream()
				.filter(answer -> answer.getQuestionId() != null)
				.collect(java.util.stream.Collectors.toMap(
						com.pms.system.pms.dto.FeedbackAnswerDTO::getQuestionId,
						answer -> answer,
						(existing, duplicate) -> {
							throw new IllegalArgumentException("Each questionnaire question must have one answer.");
						}));
		if (answersByQuestion.size() != assignedQuestions.size()
				|| !answersByQuestion.keySet().equals(assignedQuestions.stream()
						.map(FeedbackRequestQuestion::getQuestionId).collect(java.util.stream.Collectors.toSet()))) {
			throw new IllegalArgumentException("Answer every assigned questionnaire question before submitting.");
		}
		List<RatingScale> activeScales = ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc();
		List<BigDecimal> allowedRatings = activeScales.stream().map(RatingScale::getRatingValue)
				.filter(java.util.Objects::nonNull).map(BigDecimal::valueOf).toList();
		if (allowedRatings.isEmpty()) {
			throw new IllegalStateException("Configure an active rating scale before submitting 360 feedback.");
		}
		for (var answer : answersByQuestion.values()) {
			BigDecimal rating = answer.getScore();
			if (rating == null || allowedRatings.stream().noneMatch(allowed -> allowed.compareTo(rating) == 0)) {
				throw new IllegalArgumentException("Select a rating from the available rating scale.");
			}
			if (selfAssessment && (answer.getComment() == null || answer.getComment().isBlank())) {
				throw new IllegalArgumentException("Enter a self-assessment comment for every questionnaire question.");
			}
		}
	}

	private void saveQuestionnaireAnswers(Feedback feedback, Long requestId,
			List<com.pms.system.pms.dto.FeedbackAnswerDTO> answers) {
		Feedback360ScoreMapping scoreMapping = Feedback360ScoreMapping.load(systemConfigRepository);
		java.util.Map<Long, FeedbackRequestQuestion> assignedQuestionsById = feedbackRequestQuestionRepository
				.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(requestId).stream()
				.collect(java.util.stream.Collectors.toMap(
						FeedbackRequestQuestion::getQuestionId, question -> question));
		List<FeedbackAnswer> entities = answers.stream().map(answer -> {
			FeedbackRequestQuestion assignedQuestion = assignedQuestionsById.get(answer.getQuestionId());
			if (assignedQuestion == null) {
				throw new IllegalArgumentException("This question is not part of the assigned questionnaire.");
			}
			FeedbackQuestion question = feedbackQuestionRepository.findById(assignedQuestion.getQuestionId())
					.orElseThrow(() -> new IllegalStateException(
							"A question from the assigned questionnaire is missing from the question bank."));
			FeedbackAnswer entity = new FeedbackAnswer();
			entity.setFeedback(feedback);
			entity.setQuestion(question);
			entity.setAnswerChoice("MANUAL");
			entity.setScore(scoreMapping.scoreForRating(answer.getScore())
					.setScale(2, java.math.RoundingMode.HALF_UP));
			entity.setComment(answer.getComment() == null ? null : answer.getComment().trim());
			return entity;
		}).toList();
		feedbackAnswerRepository.saveAll(entities);
	}

	static BigDecimal scoreForRating(BigDecimal rating) {
		return Feedback360ScoreMapping.defaults().scoreForRating(rating);
	}

	static Integer scoreForChoice(String choice) {
		if (choice == null) {
			return null;
		}
		return switch (choice) {
			case "ALMOST_ALWAYS" -> 12;
			case "OFTEN" -> 7;
			case "SOMETIMES" -> 4;
			case "RARELY" -> 2;
			case "NEVER" -> 0;
			default -> null;
		};
	}

	private void notifyFeedbackRecipient(Feedback feedback, String requestedPriority, String goalTitle) {
		NotificationDTO notification = new NotificationDTO();
		notification.setNotificationCode("NTF" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		notification.setEmployeeId(feedback.getEmployeeId());
		notification.setNotificationType("FEEDBACK_RECEIVED");
		notification.setSubject(goalTitle == null ? "New performance feedback received" : "New goal feedback received");
		notification.setMessage(goalTitle == null ? "New performance feedback is available for you."
				: "New feedback was added for your goal: " + goalTitle + ".");
		notification.setLink(feedback.getGoalSheetId() == null ? "/feedback/my"
				: "/goal-sheets/view/" + feedback.getGoalSheetId());
		notification.setPriority(switch (requestedPriority == null ? "MEDIUM" : requestedPriority.toUpperCase(java.util.Locale.ROOT)) {
			case "LOW" -> "LOW";
			case "HIGH" -> "HIGH";
			default -> "MEDIUM";
		});
		notificationService.createNotification(notification);
	}
}
