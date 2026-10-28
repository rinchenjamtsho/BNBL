package com.pms.system.feedback.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import com.pms.system.pms.mapper.FeedbackMapper;
import com.pms.system.pms.repository.FeedbackAnswerRepository;
import com.pms.system.pms.repository.FeedbackQuestionRepository;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestQuestionRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.FeedbackRequestReviewerRepository;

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