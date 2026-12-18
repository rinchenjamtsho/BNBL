package com.pms.system.feedbackrequest.controller;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import com.pms.system.enums.FeedbackAppraiseeRole;
import com.pms.system.enums.FeedbackQuestionCategory;
import com.pms.system.enums.FeedbackRespondentType;
import com.pms.system.feedback.service.FeedbackQuestionService;
import com.pms.system.menu.service.RoleMenuPermissionService;
import com.pms.system.pms.dto.FeedbackQuestionDTO;

import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping("/feedback-requests/questions")
@RequiredArgsConstructor
public class FeedbackQuestionController {

	private final FeedbackQuestionService questionService;
	private final RoleMenuPermissionService roleMenuPermissionService;
	private static final String MENU_PATH = "/feedback-requests/questions";

	@GetMapping
	public String list(Model model, Principal principal) {
		requireMenuPermission(principal, "VIEW");
		model.addAttribute("questions", questionService.getAllQuestions());
		model.addAttribute("appraiseeRoles", FeedbackAppraiseeRole.values());
		model.addAttribute("respondentTypes", FeedbackRespondentType.values());
		model.addAttribute("canCreateQuestion", hasMenuPermission(principal, "CREATE"));
		model.addAttribute("canEditQuestion", hasMenuPermission(principal, "EDIT"));
		return "feedbackrequest/feedback-question-list";
	}

	@GetMapping("/form")
	public String form(Model model, Principal principal) {
		requireMenuPermission(principal, "VIEW");
		model.addAttribute("question", new FeedbackQuestionDTO());
		model.addAttribute("appraiseeRoles", FeedbackAppraiseeRole.values());
		model.addAttribute("respondentTypes", FeedbackRespondentType.values());
		model.addAttribute("questionCategories", FeedbackQuestionCategory.values());
		model.addAttribute("canSaveQuestion", hasMenuPermission(principal, "CREATE"));
		return "feedbackrequest/feedback-question-form";
	}

	@GetMapping("/edit/{id}")
	public String edit(@PathVariable Long id, Model model, Principal principal) {
		requireMenuPermission(principal, "VIEW");
		model.addAttribute("question", questionService.getQuestion(id));
		model.addAttribute("appraiseeRoles", FeedbackAppraiseeRole.values());
		model.addAttribute("respondentTypes", FeedbackRespondentType.values());
		model.addAttribute("questionCategories", FeedbackQuestionCategory.values());
		model.addAttribute("canSaveQuestion", hasMenuPermission(principal, "EDIT"));
		return "feedbackrequest/feedback-question-form";
	}

	@PostMapping("/save")
	public String save(@ModelAttribute("question") FeedbackQuestionDTO question, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireMenuPermission(principal, question.getId() == null ? "CREATE" : "EDIT");
		try {
			questionService.saveQuestion(question);
			redirectAttributes.addFlashAttribute("successMessage", "Question saved.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
			return question.getId() == null ? "redirect:/feedback-requests/questions/form"
					: "redirect:/feedback-requests/questions/edit/" + question.getId();
		}
		return "redirect:/feedback-requests/questions";
	}

	@PostMapping("/{id}/active")
	public String setActive(@PathVariable Long id, @ModelAttribute("active") boolean active,
			Principal principal, RedirectAttributes redirectAttributes) {
		requireMenuPermission(principal, "EDIT");
		try {
			questionService.setActive(id, active);
			redirectAttributes.addFlashAttribute("successMessage",
					active ? "Question activated." : "Question deactivated.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/feedback-requests/questions";
	}

	private void requireMenuPermission(Principal principal, String... permissionCodes) {
		if (principal == null || java.util.Arrays.stream(permissionCodes)
				.noneMatch(permission -> hasMenuPermission(principal, permission))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"You do not have the required menu permission to manage 360-degree questions.");
		}
	}

	private boolean hasMenuPermission(Principal principal, String permissionCode) {
		return principal != null
				&& roleMenuPermissionService.hasPermission(principal.getName(), MENU_PATH, permissionCode);
	}
}
