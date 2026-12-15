package com.pms.system.feedbackrequest.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.feedback.service.FeedbackQuestionService;
import com.pms.system.menu.service.RoleMenuPermissionService;
import com.pms.system.pms.dto.FeedbackQuestionDTO;

class FeedbackQuestionControllerAuthorizationTest {

	private static final String MENU_PATH = "/feedback-requests/questions";

	@Test
	void roleMenuViewPermissionAllowsQuestionnairePageWithoutSpecialRole() {
		FeedbackQuestionService questionService = mock(FeedbackQuestionService.class);
		RoleMenuPermissionService roleMenuPermissionService = mock(RoleMenuPermissionService.class);
		when(roleMenuPermissionService.hasPermission("question-editor", MENU_PATH, "VIEW")).thenReturn(true);
		when(roleMenuPermissionService.hasPermission("question-editor", MENU_PATH, "CREATE")).thenReturn(false);
		when(roleMenuPermissionService.hasPermission("question-editor", MENU_PATH, "EDIT")).thenReturn(true);
		when(questionService.getAllQuestions()).thenReturn(List.of());
		FeedbackQuestionController controller = new FeedbackQuestionController(questionService,
				roleMenuPermissionService);
		var user = new UsernamePasswordAuthenticationToken("question-editor", "password", List.of());
		ExtendedModelMap model = new ExtendedModelMap();

		String view = controller.list(model, user);

		assertEquals("feedbackrequest/feedback-question-list", view);
		assertEquals(false, model.getAttribute("canCreateQuestion"));
		assertEquals(true, model.getAttribute("canEditQuestion"));
	}

	@Test
	void deniesQuestionnairePageWhenRoleMenuViewIsNotGranted() {
		FeedbackQuestionService questionService = mock(FeedbackQuestionService.class);
		RoleMenuPermissionService roleMenuPermissionService = mock(RoleMenuPermissionService.class);
		when(roleMenuPermissionService.hasPermission("employee", MENU_PATH, "VIEW")).thenReturn(false);
		FeedbackQuestionController controller = new FeedbackQuestionController(questionService,
				roleMenuPermissionService);
		var user = new UsernamePasswordAuthenticationToken("employee", "password", List.of());

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> controller.list(new ExtendedModelMap(), user));

		assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
		verify(questionService, never()).getAllQuestions();
	}

	@Test
	void roleMenuViewPermissionOpensQuestionFormWithoutCreatePermission() {
		FeedbackQuestionService questionService = mock(FeedbackQuestionService.class);
		RoleMenuPermissionService roleMenuPermissionService = mock(RoleMenuPermissionService.class);
		when(roleMenuPermissionService.hasPermission("question-editor", MENU_PATH, "VIEW")).thenReturn(true);
		when(roleMenuPermissionService.hasPermission("question-editor", MENU_PATH, "CREATE")).thenReturn(false);
		FeedbackQuestionController controller = new FeedbackQuestionController(questionService,
				roleMenuPermissionService);
		var user = new UsernamePasswordAuthenticationToken("question-editor", "password", List.of());
		ExtendedModelMap model = new ExtendedModelMap();

		String view = controller.form(model, user);

		assertEquals("feedbackrequest/feedback-question-form", view);
		assertEquals(false, model.getAttribute("canSaveQuestion"));
	}

	@Test
	void saveFailureUsesPopupErrorFlashAttribute() {
		FeedbackQuestionService questionService = mock(FeedbackQuestionService.class);
		RoleMenuPermissionService roleMenuPermissionService = mock(RoleMenuPermissionService.class);
		when(roleMenuPermissionService.hasPermission("question-editor", MENU_PATH, "CREATE")).thenReturn(true);
		org.mockito.Mockito.doThrow(new IllegalStateException("Question is already in use."))
				.when(questionService).saveQuestion(org.mockito.ArgumentMatchers.any(FeedbackQuestionDTO.class));
		FeedbackQuestionController controller = new FeedbackQuestionController(questionService,
				roleMenuPermissionService);
		FeedbackQuestionDTO question = new FeedbackQuestionDTO();
		RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();

		assertEquals("redirect:/feedback-requests/questions/form",
				controller.save(question, () -> "question-editor", redirectAttributes));

		assertTrue(redirectAttributes.getFlashAttributes().containsKey("errorMessage"));
		assertEquals("Question is already in use.",
				redirectAttributes.getFlashAttributes().get("errorMessage"));
	}
}
