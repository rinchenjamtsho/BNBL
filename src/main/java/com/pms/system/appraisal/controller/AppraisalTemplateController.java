package com.pms.system.appraisal.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.appraisal.service.AppraisalTemplateService;
import com.pms.system.pms.dto.AppraisalTemplateDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@RequestMapping("/appraisal-templates")
@Slf4j
public class AppraisalTemplateController {

	private final AppraisalTemplateService appraisalTemplateService;

	private static final String DISPLAY_TEMPLATE_FORM = "appraisal/appraisal-template-form";
	private static final String DISPLAY_TEMPLATE_LIST = "appraisal/appraisal-template-list";

	@GetMapping
	public String index() {
		return "redirect:/appraisal-templates/all";
	}

	@GetMapping("/form")
	public String showTemplateForm(Model model) {
		log.info("Get the appraisal template form");
		AppraisalTemplateDTO template = new AppraisalTemplateDTO();
		model.addAttribute("template", template);
		return DISPLAY_TEMPLATE_FORM;
	}

	@PostMapping("/save")
	public String saveTemplate(@Valid @ModelAttribute("template") AppraisalTemplateDTO templateDTO, BindingResult result,
			RedirectAttributes redirectAttributes) {

		if (result.hasErrors()) {
			log.info("error happened");
			redirectAttributes.addFlashAttribute("error", "There was some error encountered, try again!.");
			return DISPLAY_TEMPLATE_FORM;
		}

		if (templateDTO.getId() == null) {
			appraisalTemplateService.createAppraisalTemplate(templateDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Appraisal template created successfully.");
		} else {
			appraisalTemplateService.updateAppraisalTemplate(templateDTO.getId(), templateDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Appraisal template updated successfully.");
		}

		return "redirect:/appraisal-templates/form";
	}

	@GetMapping("/all")
	public String showAllTemplates(Model model, Authentication authentication) {
		log.info("Show all appraisal templates");
		List<AppraisalTemplateDTO> templates = appraisalTemplateService.getAllAppraisalTemplates();
		model.addAttribute("templates", templates);
		model.addAttribute("canManageTemplates", authentication.getAuthorities().stream()
				.anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())));
		return DISPLAY_TEMPLATE_LIST;
	}

	@GetMapping("/active")
	public ResponseEntity<List<AppraisalTemplateDTO>> getActiveAppraisalTemplates() {
		return ResponseEntity.ok(appraisalTemplateService.getActiveAppraisalTemplates());
	}

	@GetMapping("/edit/{id}")
	public String editTemplate(@PathVariable Long id, Model model) {
		AppraisalTemplateDTO template = appraisalTemplateService.getAppraisalTemplateById(id);
		model.addAttribute("template", template);
		return DISPLAY_TEMPLATE_FORM;
	}

	@GetMapping("/code/{templateCode}")
	public ResponseEntity<AppraisalTemplateDTO> getAppraisalTemplateByCode(@PathVariable String templateCode) {
		return ResponseEntity.ok(appraisalTemplateService.getAppraisalTemplateByCode(templateCode));
	}

	@GetMapping("/employee-group/{employeeGroupId}")
	public ResponseEntity<List<AppraisalTemplateDTO>> getByEmployeeGroupId(@PathVariable Long employeeGroupId) {
		return ResponseEntity.ok(appraisalTemplateService.getByEmployeeGroupId(employeeGroupId));
	}

	@PutMapping("/{id}")
	public ResponseEntity<AppraisalTemplateDTO> updateAppraisalTemplate(@PathVariable Long id,
			@RequestBody AppraisalTemplateDTO dto) {
		log.info("Request to update appraisal template ID: {}", id);
		return ResponseEntity.ok(appraisalTemplateService.updateAppraisalTemplate(id, dto));
	}

	@PatchMapping("/{id}/deactivate")
	public ResponseEntity<Void> deactivateAppraisalTemplate(@PathVariable Long id) {
		log.info("Request to deactivate appraisal template ID: {}", id);
		appraisalTemplateService.deactivateAppraisalTemplate(id);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/activate")
	public ResponseEntity<Void> activateAppraisalTemplate(@PathVariable Long id) {
		log.info("Request to activate appraisal template ID: {}", id);
		appraisalTemplateService.activateAppraisalTemplate(id);
		return ResponseEntity.noContent().build();
	}
}
