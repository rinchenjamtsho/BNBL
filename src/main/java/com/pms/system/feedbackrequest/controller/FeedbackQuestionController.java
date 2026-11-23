package com.pms.system.feedbackrequest.controller;

import java.security.Principal;

import org.springframework.security.core.Authentication;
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
import com.pms.system.feedback.service.FeedbackQuestionService;
import com.pms.system.pms.dto.FeedbackQuestionDTO;
import com.pms.system.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping("/feedback-requests/questions")
@RequiredArgsConstructor
public class FeedbackQuestionController {

	private final FeedbackQuestionService questionService;
	private final UserRepository userRepository;

	@GetMapping
	public String list(Model model, Principal principal) {
		requireHrAdministrator(principal);
		model.addAttribute("questions", questionService.getAllQuestions());
		model.addAttribute("appraiseeRoles", FeedbackAppraiseeRole.values());
		model.addAttribute("canAssignEditors", isHrAdministrator(principal));
		return "feedbackrequest/feedback-question-list";
	}

	@GetMapping("/form")
	public String form(Model model, Principal principal) {
		requireHrAdministrator(principal);
		model.addAttribute("question", new FeedbackQuestionDTO());
		model.addAttribute("appraiseeRoles", FeedbackAppraiseeRole.values());
		model.addAttribute("questionCategories", FeedbackQuestionCategory.values());
		return "feedbackrequest/feedback-question-form";
	}

	@GetMapping("/edit/{id}")
	public String edit(@PathVariable Long id, Model model, Principal principal) {
		requireHrAdministrator(principal);
		model.addAttribute("question", questionService.getQuestion(id));
		model.addAttribute("appraiseeRoles", FeedbackAppraiseeRole.values());
		model.addAttribute("questionCategories", FeedbackQuestionCategory.values());
		return "feedbackrequest/feedback-question-form";
	}

	@PostMapping("/save")
	public String save(@ModelAttribute("question") FeedbackQuestionDTO question, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireHrAdministrator(principal);
		try {
			questionService.saveQuestion(question);
			redirectAttributes.addFlashAttribute("successMessage", "Question saved.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
			return question.getId() == null ? "redirect:/feedback-requests/questions/form"
					: "redirect:/feedback-requests/questions/edit/" + question.getId();
		}
		return "redirect:/feedback-requests/questions";
	}

	@PostMapping("/{id}/active")
	public String setActive(@PathVariable Long id, @ModelAttribute("active") boolean active,
			Principal principal, RedirectAttributes redirectAttributes) {
		requireHrAdministrator(principal);
		try {
			questionService.setActive(id, active);
			redirectAttributes.addFlashAttribute("successMessage",
					active ? "Question activated." : "Question deactivated.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/feedback-requests/questions";
	}

	private void requireHrAdministrator(Principal principal) {
		Authentication authentication = principal instanceof Authentication principalAuthentication
				? principalAuthentication
				: org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.isAuthenticated()
				&& authentication.getAuthorities().stream().map(authority -> authority.getAuthority())
						.map(this::normalizeRole)
						.anyMatch(role -> isHrAdministratorRole(role) || isQuestionnaireEditorRole(role))) {
			return;
		}
		boolean accountRoleMatch = principal != null && userRepository.findByUsername(principal.getName())
				.stream().flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.map(this::normalizeRole)
				.anyMatch(role -> isHrAdministratorRole(role) || isQuestionnaireEditorRole(role));
		if (!accountRoleMatch) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only an authorized user or assigned questionnaire editor can manage 360-degree questions.");
		}
	}

	private boolean isHrAdministrator(Principal principal) {
		Authentication authentication = principal instanceof Authentication principalAuthentication
				? principalAuthentication
				: org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.isAuthenticated()
				&& authentication.getAuthorities().stream().map(authority -> authority.getAuthority())
						.map(this::normalizeRole)
						.anyMatch(this::isHrAdministratorRole)) {
			return true;
		}
		return principal != null && userRepository.findByUsername(principal.getName())
				.stream().flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.map(this::normalizeRole)
				.anyMatch(this::isHrAdministratorRole);
	}

	private String normalizeRole(String role) {
		return role == null ? "" : role.trim().toUpperCase(java.util.Locale.ROOT);
	}

	private boolean isHrAdministratorRole(String role) {
		return "ADMIN".equals(role) || "ROLE_ADMIN".equals(role)
				|| "APPROVER".equals(role) || "ROLE_APPROVER".equals(role)
				|| "HR_ADMIN".equals(role) || "ROLE_HR_ADMIN".equals(role)
				|| "HR_ADMINISTRATOR".equals(role) || "ROLE_HR_ADMINISTRATOR".equals(role);
	}

	private boolean isQuestionnaireEditorRole(String role) {
		return "360_QUESTIONNAIRE_EDITOR".equals(role) || "ROLE_360_QUESTIONNAIRE_EDITOR".equals(role);
	}
}
