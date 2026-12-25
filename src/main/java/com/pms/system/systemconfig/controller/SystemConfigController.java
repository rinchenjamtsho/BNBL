package com.pms.system.systemconfig.controller;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.menu.service.RoleMenuPermissionService;
import com.pms.system.pms.dto.ExecutiveAppraisalWeightProposalDTO;
import com.pms.system.pms.dto.SystemConfigDTO;
import com.pms.system.systemconfig.service.ExecutiveAppraisalWeightConfiguration;
import com.pms.system.systemconfig.service.SystemConfigService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Controller
@RequiredArgsConstructor
@RequestMapping("/system-config")
public class SystemConfigController {

	private final SystemConfigService systemConfigService;
	private final RoleMenuPermissionService roleMenuPermissionService;

	private static String DISPLAY_CONFIG_FORM = "systemconfig/system-config-form";
	private static String DISPLAY_CONFIG_LIST = "systemconfig/system-config-list";

	@GetMapping
	public String index() {
		return "redirect:/system-config/all";
	}

	@GetMapping("/form")
	public String showSystemConfigForm(Model model) {
		log.info("Get the system config form");
		SystemConfigDTO config = new SystemConfigDTO();
		model.addAttribute("config", config);
		return DISPLAY_CONFIG_FORM;
	}

	@PostMapping("/save")
	public String saveSystemConfig(@Valid @ModelAttribute("config") SystemConfigDTO configDTO, BindingResult result,
			RedirectAttributes redirectAttributes) {

		if (result.hasErrors()) {
			log.info("error happened");
			redirectAttributes.addFlashAttribute("error", "There was some error encountered, try again!.");
			return DISPLAY_CONFIG_FORM;
		}

		if (configDTO.getId() == null) {
			systemConfigService.createSystemConfig(configDTO);
			redirectAttributes.addFlashAttribute("successMessage", "System config created successfully.");
		} else {
			systemConfigService.updateSystemConfig(configDTO.getId(), configDTO);
			redirectAttributes.addFlashAttribute("successMessage", "System config updated successfully.");
		}

		return "redirect:/system-config/all";
	}

	@GetMapping("/all")
	public String showAllSystemConfigs(Model model) {
		log.info("Show all system configs");
		List<SystemConfigDTO> configs = systemConfigService.getAllSystemConfigs();
		model.addAttribute("configs", configs);
		return DISPLAY_CONFIG_LIST;
	}

	@GetMapping("/executive-weights")
	public String showExecutiveAppraisalWeights(Model model, Principal principal) {
		ExecutiveAppraisalWeightConfiguration weights =
				systemConfigService.getExecutiveAppraisalWeightConfiguration();
		model.addAttribute("individualWeightPercent", weights.individualWeightPercent());
		model.addAttribute("corporateWeightPercent", weights.corporateWeightPercent());
		model.addAttribute("canEditConfiguration", principal != null
				&& (roleMenuPermissionService.hasPermission(
						principal.getName(), "/system-config/executive-weights", "CREATE")
						|| roleMenuPermissionService.hasPermission(
								principal.getName(), "/system-config/executive-weights", "EDIT")));
		return "systemconfig/executive-appraisal-weights";
	}

	@PostMapping("/executive-weights")
	public String updateExecutiveAppraisalWeights(
			@RequestParam BigDecimal individualWeightPercent,
			@RequestParam BigDecimal corporateWeightPercent,
			Principal principal, RedirectAttributes redirectAttributes) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
					"Sign in to update executive appraisal weights.");
		}
		try {
			systemConfigService.updateExecutiveAppraisalWeightConfiguration(
					individualWeightPercent, corporateWeightPercent, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage",
					"Executive final-rating weights were updated.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/system-config/executive-weights";
	}

	@GetMapping("/active")
	public ResponseEntity<List<SystemConfigDTO>> getActiveSystemConfigs() {
		return ResponseEntity.ok(systemConfigService.getActiveSystemConfigs());
	}

	@GetMapping("/edit/{id}")
	public String editSystemConfig(@PathVariable Long id, Model model) {
		SystemConfigDTO config = systemConfigService.getSystemConfigById(id);
		model.addAttribute("config", config);
		return DISPLAY_CONFIG_FORM;
	}

	@GetMapping("/key/{configKey}")
	public ResponseEntity<SystemConfigDTO> getSystemConfigByKey(@PathVariable String configKey) {
		return ResponseEntity.ok(systemConfigService.getSystemConfigByKey(configKey));
	}

	@GetMapping("/type/{configType}")
	public ResponseEntity<List<SystemConfigDTO>> getByConfigType(@PathVariable String configType) {
		return ResponseEntity.ok(systemConfigService.getByConfigType(configType));
	}

	@PutMapping("/{id}")
	public ResponseEntity<SystemConfigDTO> updateSystemConfig(@PathVariable Long id, @RequestBody SystemConfigDTO dto) {
		log.info("Request to update system config ID: {}", id);
		return ResponseEntity.ok(systemConfigService.updateSystemConfig(id, dto));
	}

	@PostMapping("/executive-weights/proposals")
	public ResponseEntity<Void> proposeExecutiveAppraisalWeights(
			@Valid @RequestBody ExecutiveAppraisalWeightProposalDTO proposal, Principal principal) {
		systemConfigService.proposeExecutiveAppraisalWeights(proposal, requireUsername(principal));
		return ResponseEntity.accepted().build();
	}

	@PostMapping("/executive-weights/approve")
	public ResponseEntity<Void> approveExecutiveAppraisalWeights(
			@Valid @RequestBody ExecutiveAppraisalWeightProposalDTO proposal, Principal principal) {
		systemConfigService.approveExecutiveAppraisalWeights(proposal, requireUsername(principal));
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/deactivate")
	public ResponseEntity<Void> deactivateSystemConfig(@PathVariable Long id) {
		log.info("Request to deactivate system config ID: {}", id);
		systemConfigService.deactivateSystemConfig(id);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/activate")
	public ResponseEntity<Void> activateSystemConfig(@PathVariable Long id) {
		log.info("Request to activate system config ID: {}", id);
		systemConfigService.activateSystemConfig(id);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteSystemConfig(@PathVariable Long id) {
		log.info("Request to delete system config ID: {}", id);
		systemConfigService.deleteSystemConfig(id);
		return ResponseEntity.noContent().build();
	}

	private String requireUsername(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to manage appraisal configuration.");
		}
		return principal.getName();
	}

}
