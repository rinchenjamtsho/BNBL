package com.pms.system.feedback.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.FeedbackDTO;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Feedback;
import com.pms.system.pms.entity.FeedbackAnswer;
import com.pms.system.pms.entity.FeedbackQuestion;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.FeedbackRequestQuestion;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.mapper.FeedbackMapper;
import com.pms.system.pms.repository.FeedbackAnswerRepository;
import com.pms.system.pms.repository.FeedbackQuestionRepository;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestQuestionRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.FeedbackRequestReviewerRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.pms.repository.SystemConfigRepository;
import com.pms.system.systemconfig.Feedback360ScoreMapping;

@ExtendWith(MockitoExtension.class)
class FeedbackServiceImplTest {

	@Mock private FeedbackRepository feedbackRepository;
	@Mock private FeedbackRequestRepository feedbackRequestRepository;
	@Mock private FeedbackRequestReviewerRepository feedbackRequestReviewerRepository;
	@Mock private FeedbackAnswerRepository feedbackAnswerRepository;
	@Mock private FeedbackQuestionRepository feedbackQuestionRepository;
	@Mock private FeedbackRequestQuestionRepository feedbackRequestQuestionRepository;
	@Mock private NotificationService notificationService;
	@Mock private EmployeeRepository employeeRepository;
	@Mock private FeedbackMapper feedbackMapper;
	@Mock private RatingScaleRepository ratingScaleRepository;
	@Mock private SystemConfigRepository systemConfigRepository;
	@InjectMocks private FeedbackServiceImpl service;

	@Test
	void answerChoicesMapToTheDocumented360ScoreScale() {
		assertEquals(12, FeedbackServiceImpl.scoreForChoice("ALMOST_ALWAYS"));
		assertEquals(7, FeedbackServiceImpl.scoreForChoice("OFTEN"));
		assertEquals(4, FeedbackServiceImpl.scoreForChoice("SOMETIMES"));
		assertEquals(2, FeedbackServiceImpl.scoreForChoice("RARELY"));
		assertEquals(0, FeedbackServiceImpl.scoreForChoice("NEVER"));
	}

	@Test
	void numericRatingsMapToThe360ScoreScale() {
		assertEquals(new BigDecimal("12"), FeedbackServiceImpl.scoreForRating(new BigDecimal("1")));
		assertEquals(new BigDecimal("7"), FeedbackServiceImpl.scoreForRating(new BigDecimal("2")));
		assertEquals(new BigDecimal("4"), FeedbackServiceImpl.scoreForRating(new BigDecimal("3")));
		assertEquals(new BigDecimal("2"), FeedbackServiceImpl.scoreForRating(new BigDecimal("4")));
		assertEquals(new BigDecimal("0"), FeedbackServiceImpl.scoreForRating(new BigDecimal("5")));
		assertEquals(new BigDecimal("2.3"), FeedbackServiceImpl.scoreForRating(new BigDecimal("2.3")));
	}

	@Test
	void savesDecimalSelfRatingsAndRequiredQuestionComments() {
		FeedbackDTO dto = new FeedbackDTO();
		dto.setFeedbackCode("FB-SELF-360");
		dto.setEmployeeId(22L);
		dto.setReviewerId(22L);
		dto.setFeedbackRequestId(31L);
		dto.setFeedbackSource("360");
		com.pms.system.pms.dto.FeedbackAnswerDTO submittedAnswer =
				new com.pms.system.pms.dto.FeedbackAnswerDTO();
		submittedAnswer.setQuestionId(51L);
		submittedAnswer.setScore(new BigDecimal("2.3"));
		submittedAnswer.setComment("I consistently meet this requirement.");
		dto.setQuestionnaireAnswers(List.of(submittedAnswer));

		FeedbackRequest request = new FeedbackRequest();
		request.setId(31L);
		request.setEmployeeId(22L);
		request.setFeedbackType("360");
		request.setStatus("PENDING");
		FeedbackRequestQuestion assignedQuestion = new FeedbackRequestQuestion();
		assignedQuestion.setQuestionId(51L);
		assignedQuestion.setRespondentType("SELF");
		FeedbackRequestQuestion nomineeQuestion = new FeedbackRequestQuestion();
		nomineeQuestion.setQuestionId(52L);
		nomineeQuestion.setRespondentType("NOMINEE");
		FeedbackQuestion question = new FeedbackQuestion();
		question.setId(51L);
		Feedback feedback = new Feedback();
		feedback.setId(81L);
		Employee employee = new Employee();
		employee.setId(22L);
		RatingScale minimum = new RatingScale();
		minimum.setRatingValue(1.0);
		RatingScale maximum = new RatingScale();
		maximum.setRatingValue(5.0);
		RatingScale decimalRating = new RatingScale();
		decimalRating.setRatingValue(2.3);

		when(feedbackRepository.existsByFeedbackCode("FB-SELF-360")).thenReturn(false);
		when(feedbackMapper.toEntity(dto)).thenReturn(feedback);
		when(feedbackRequestRepository.findById(31L)).thenReturn(Optional.of(request));
		when(feedbackRequestReviewerRepository.existsByFeedbackRequestIdAndReviewerId(31L, 22L)).thenReturn(true);
		when(feedbackRepository.existsByFeedbackRequestIdAndReviewerId(31L, 22L)).thenReturn(false);
		when(feedbackRequestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(31L))
				.thenReturn(List.of(assignedQuestion, nomineeQuestion));
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc())
				.thenReturn(List.of(minimum, decimalRating, maximum));
		when(employeeRepository.findById(22L)).thenReturn(Optional.of(employee));
		when(feedbackRepository.save(feedback)).thenReturn(feedback);
		when(feedbackQuestionRepository.findById(51L)).thenReturn(Optional.of(question));
		when(feedbackRequestReviewerRepository.findByFeedbackRequestId(31L)).thenReturn(List.of());
		when(feedbackRepository.findByFeedbackRequestId(31L)).thenReturn(List.of());
		when(feedbackMapper.toDTO(feedback)).thenReturn(dto);

		service.createFeedback(dto);

		ArgumentCaptor<Iterable<FeedbackAnswer>> answerCaptor = ArgumentCaptor.forClass(Iterable.class);
		verify(feedbackAnswerRepository).saveAll(answerCaptor.capture());
		FeedbackAnswer savedAnswer = answerCaptor.getValue().iterator().next();
		assertEquals(new BigDecimal("2.30"), savedAnswer.getScore());
		assertEquals("I consistently meet this requirement.", savedAnswer.getComment());
	}

	@Test
	void saves360RatingsUsingConfiguredScoreMapping() {
		FeedbackDTO dto = new FeedbackDTO();
		dto.setFeedbackCode("FB-SELF-360-CONFIG");
		dto.setEmployeeId(22L);
		dto.setReviewerId(22L);
		dto.setFeedbackRequestId(31L);
		dto.setFeedbackSource("360");
		com.pms.system.pms.dto.FeedbackAnswerDTO submittedAnswer =
				new com.pms.system.pms.dto.FeedbackAnswerDTO();
		submittedAnswer.setQuestionId(51L);
		submittedAnswer.setScore(new BigDecimal("2"));
		submittedAnswer.setComment("I often demonstrate this behavior.");
		dto.setQuestionnaireAnswers(List.of(submittedAnswer));

		FeedbackRequest request = new FeedbackRequest();
		request.setId(31L);
		request.setEmployeeId(22L);
		request.setFeedbackType("360");
		request.setStatus("PENDING");
		FeedbackRequestQuestion assignedQuestion = new FeedbackRequestQuestion();
		assignedQuestion.setQuestionId(51L);
		FeedbackQuestion question = new FeedbackQuestion();
		question.setId(51L);
		Feedback feedback = new Feedback();
		feedback.setId(82L);
		Employee employee = new Employee();
		employee.setId(22L);
		RatingScale minimum = new RatingScale();
		minimum.setRatingValue(1.0);
		RatingScale selected = new RatingScale();
		selected.setRatingValue(2.0);
		RatingScale maximum = new RatingScale();
		maximum.setRatingValue(5.0);
		SystemConfig configuredOftenScore = new SystemConfig();
		configuredOftenScore.setConfigValue("8.5");
		configuredOftenScore.setActive(true);

		when(feedbackRepository.existsByFeedbackCode("FB-SELF-360-CONFIG")).thenReturn(false);
		when(feedbackMapper.toEntity(dto)).thenReturn(feedback);
		when(feedbackRequestRepository.findById(31L)).thenReturn(Optional.of(request));
		when(feedbackRequestReviewerRepository.existsByFeedbackRequestIdAndReviewerId(31L, 22L)).thenReturn(true);
		when(feedbackRepository.existsByFeedbackRequestIdAndReviewerId(31L, 22L)).thenReturn(false);
		when(feedbackRequestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(31L))
				.thenReturn(List.of(assignedQuestion));
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc())
				.thenReturn(List.of(minimum, selected, maximum));
		when(employeeRepository.findById(22L)).thenReturn(Optional.of(employee));
		when(feedbackRepository.save(feedback)).thenReturn(feedback);
		when(feedbackQuestionRepository.findById(51L)).thenReturn(Optional.of(question));
		when(feedbackRequestReviewerRepository.findByFeedbackRequestId(31L)).thenReturn(List.of());
		when(feedbackRepository.findByFeedbackRequestId(31L)).thenReturn(List.of());
		when(feedbackMapper.toDTO(feedback)).thenReturn(dto);
		when(systemConfigRepository.findByConfigKey(Feedback360ScoreMapping.ALMOST_ALWAYS_KEY))
				.thenReturn(Optional.empty());
		when(systemConfigRepository.findByConfigKey(Feedback360ScoreMapping.OFTEN_KEY))
				.thenReturn(Optional.of(configuredOftenScore));
		when(systemConfigRepository.findByConfigKey(Feedback360ScoreMapping.SOMETIMES_KEY))
				.thenReturn(Optional.empty());
		when(systemConfigRepository.findByConfigKey(Feedback360ScoreMapping.RARELY_KEY))
				.thenReturn(Optional.empty());
		when(systemConfigRepository.findByConfigKey(Feedback360ScoreMapping.NEVER_KEY))
				.thenReturn(Optional.empty());

		service.createFeedback(dto);

		ArgumentCaptor<Iterable<FeedbackAnswer>> answerCaptor = ArgumentCaptor.forClass(Iterable.class);
		verify(feedbackAnswerRepository).saveAll(answerCaptor.capture());
		assertEquals(new BigDecimal("8.50"), answerCaptor.getValue().iterator().next().getScore());
	}

	@Test
	void rejectsSelfAssessmentWithoutACommentForEachQuestion() {
		FeedbackDTO dto = new FeedbackDTO();
		dto.setFeedbackCode("FB-SELF-NO-COMMENT");
		dto.setEmployeeId(22L);
		dto.setReviewerId(22L);
		dto.setFeedbackRequestId(31L);
		dto.setFeedbackSource("360");
		com.pms.system.pms.dto.FeedbackAnswerDTO submittedAnswer =
				new com.pms.system.pms.dto.FeedbackAnswerDTO();
		submittedAnswer.setQuestionId(51L);
		submittedAnswer.setScore(new BigDecimal("2.3"));
		dto.setQuestionnaireAnswers(List.of(submittedAnswer));
		FeedbackRequest request = new FeedbackRequest();
		request.setId(31L);
		request.setEmployeeId(22L);
		request.setFeedbackType("360");
		request.setStatus("PENDING");
		FeedbackRequestQuestion assignedQuestion = new FeedbackRequestQuestion();
		assignedQuestion.setQuestionId(51L);

		when(feedbackRepository.existsByFeedbackCode("FB-SELF-NO-COMMENT")).thenReturn(false);
		when(feedbackMapper.toEntity(dto)).thenReturn(new Feedback());
		when(feedbackRequestRepository.findById(31L)).thenReturn(Optional.of(request));
		when(feedbackRequestReviewerRepository.existsByFeedbackRequestIdAndReviewerId(31L, 22L)).thenReturn(true);
		when(feedbackRepository.existsByFeedbackRequestIdAndReviewerId(31L, 22L)).thenReturn(false);
		when(feedbackRequestQuestionRepository.findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(31L))
				.thenReturn(List.of(assignedQuestion));
		RatingScale minimum = new RatingScale();
		minimum.setRatingValue(1.0);
		RatingScale maximum = new RatingScale();
		maximum.setRatingValue(5.0);
		when(ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc()).thenReturn(List.of(minimum, maximum));

		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> service.createFeedback(dto));
	}

	@Test
	void goalFeedbackNotificationUsesSelectedPriorityAndLinksToGoalSheet() {
		FeedbackDTO dto = new FeedbackDTO();
		dto.setFeedbackCode("FB-2026-001");
		dto.setEmployeeId(22L);
		dto.setReviewerId(17L);
		dto.setGoalSheetId(31L);
		dto.setGoalTitle("Improve service quality");
		dto.setFeedbackType("CONSTRUCTIVE");
		dto.setFeedbackSource("GOAL_SHEET");
		dto.setNotificationPriority("HIGH");
		Feedback feedback = new Feedback();
		feedback.setEmployeeId(22L);
		feedback.setReviewerId(17L);
		feedback.setGoalSheetId(31L);
		feedback.setFeedbackType("CONSTRUCTIVE");
		feedback.setFeedbackSource("GOAL_SHEET");
		feedback.setFeedbackContent("Please prioritize this goal.");
		Employee recipient = new Employee();
		recipient.setId(22L);
		Employee reviewer = new Employee();
		reviewer.setId(17L);
		when(feedbackRepository.existsByFeedbackCode("FB-2026-001")).thenReturn(false);
		when(feedbackMapper.toEntity(dto)).thenReturn(feedback);
		when(employeeRepository.findById(22L)).thenReturn(Optional.of(recipient));
		when(employeeRepository.findById(17L)).thenReturn(Optional.of(reviewer));
		when(feedbackRepository.save(feedback)).thenReturn(feedback);
		when(feedbackMapper.toDTO(feedback)).thenReturn(dto);

		service.createFeedback(dto);

		ArgumentCaptor<NotificationDTO> notificationCaptor = ArgumentCaptor.forClass(NotificationDTO.class);
		verify(notificationService).createNotification(notificationCaptor.capture());
		assertEquals(22L, notificationCaptor.getValue().getEmployeeId());
		assertEquals("HIGH", notificationCaptor.getValue().getPriority());
		assertEquals("/goal-sheets/view/31", notificationCaptor.getValue().getLink());
		org.junit.jupiter.api.Assertions.assertTrue(
				notificationCaptor.getValue().getMessage().contains("Improve service quality"));
	}
}