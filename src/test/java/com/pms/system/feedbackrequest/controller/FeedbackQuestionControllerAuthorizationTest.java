package com.pms.system.feedbackrequest.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.ui.ExtendedModelMap;

import com.pms.system.feedback.service.FeedbackQuestionService;
import com.pms.system.user.repository.UserRepository;

class FeedbackQuestionControllerAuthorizationTest {

	@Test
	void recognizesAdministratorFromAuthenticatedAuthorities() {
		FeedbackQuestionService questionService = mock(FeedbackQuestionService.class);
		UserRepository userRepository = mock(UserRepository.class);
		when(questionService.getAllQuestions()).thenReturn(List.of());
		FeedbackQuestionController controller = new FeedbackQuestionController(questionService, userRepository);
		var authentication = new UsernamePasswordAuthenticationToken("ttobgay", "password",
				List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

		String view = controller.list(new ExtendedModelMap(), authentication);

		assertEquals("feedbackrequest/feedback-question-list", view);
		verifyNoInteractions(userRepository);
	}

	@Test
	void recognizesApproverAuthorityPromotedToAdministratorByUserService() {
		FeedbackQuestionService questionService = mock(FeedbackQuestionService.class);
		UserRepository userRepository = mock(UserRepository.class);
		when(questionService.getAllQuestions()).thenReturn(List.of());
		FeedbackQuestionController controller = new FeedbackQuestionController(questionService, userRepository);
		var authentication = new UsernamePasswordAuthenticationToken("approver", "password",
				List.of(new SimpleGrantedAuthority("ROLE_APPROVER")));

		String view = controller.list(new ExtendedModelMap(), authentication);

		assertEquals("feedbackrequest/feedback-question-list", view);
		verifyNoInteractions(userRepository);
	}

	@Test
	void allowsAssignedQuestionnaireEditorToManageQuestions() {
		FeedbackQuestionService questionService = mock(FeedbackQuestionService.class);
		UserRepository userRepository = mock(UserRepository.class);
		when(questionService.getAllQuestions()).thenReturn(List.of());
		FeedbackQuestionController controller = new FeedbackQuestionController(questionService, userRepository);
		var editor = new UsernamePasswordAuthenticationToken("question-editor", "password",
				List.of(new SimpleGrantedAuthority("ROLE_360_QUESTIONNAIRE_EDITOR")));

		String view = controller.list(new ExtendedModelMap(), editor);

		assertEquals("feedbackrequest/feedback-question-list", view);
	}
}
