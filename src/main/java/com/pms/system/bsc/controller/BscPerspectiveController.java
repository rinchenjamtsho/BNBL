package com.pms.system.bsc.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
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

import com.pms.system.bsc.service.BscPerspectiveService;
import com.pms.system.pms.dto.BscPerspectiveDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@RequestMapping("/bsc-perspectives")
@Slf4j
public class BscPerspectiveController {

	private final BscPerspectiveService bscPerspectiveService;

	private static final String DISPLAY_BSC_PERSPECTIVE_FORM = "bsc/bsc-perspective-form";
	private static final String DISPLAY_BSC_PERSPECTIVE_LIST = "bsc/bsc-perspective-list";

	@GetMapping
	public String index() {
		return "redirect:/bsc-perspectives/all";
	}

	@GetMapping("/form")
	public String showBscPerspectiveForm(Model model) {
		log.info("Get the BSC perspective form");
		BscPerspectiveDTO perspective = new BscPerspectiveDTO();
		model.addAttribute("perspective", perspective);
		return DISPLAY_BSC_PERSPECTIVE_FORM;
	}

	@PostMapping("/save")
	public String saveBscPerspective(@Valid @ModelAttribute("perspective") BscPerspectiveDTO perspectiveDTO,
			BindingResult result, RedirectAttributes redirectAttributes) {

		if (result.hasErrors()) {
			log.info("error happened");
			redirectAttributes.addFlashAttribute("error", "There was some error encountered, try again!.");
			return DISPLAY_BSC_PERSPECTIVE_FORM;
		}

		if (perspectiveDTO.getId() == null) {
			bscPerspectiveService.createBscPerspective(perspectiveDTO);
			redirectAttributes.addFlashAttribute("successMessage", "BSC perspective created successfully.");
		} else {
			bscPerspectiveService.updateBscPerspective(perspectiveDTO.getId(), perspectiveDTO);
			redirectAttributes.addFlashAttribute("successMessage", "BSC perspective updated successfully.");
		}

		return "redirect:/bsc-perspectives/form";
	}

	@GetMapping("/all")
	public String showAllBscPerspectives(Model model) {
		log.info("Show all BSC perspectives");
		List<BscPerspectiveDTO> perspectives = bscPerspectiveService.getAllBscPerspectives();
		model.addAttribute("perspectives", perspectives);
		return DISPLAY_BSC_PERSPECTIVE_LIST;
	}

	@GetMapping("/active")
	public ResponseEntity<List<BscPerspectiveDTO>> getActiveBscPerspectives() {
		return ResponseEntity.ok(bscPerspectiveService.getActiveBscPerspectives());
	}

	@GetMapping("/edit/{id}")
	public String editBscPerspective(@PathVariable Long id, Model model) {
		BscPerspectiveDTO perspective = bscPerspectiveService.getBscPerspectiveById(id);
		model.addAttribute("perspective", perspective);
		return DISPLAY_BSC_PERSPECTIVE_FORM;
	}

	@GetMapping("/code/{perspectiveCode}")
	public ResponseEntity<BscPerspectiveDTO> getBscPerspectiveByCode(@PathVariable String perspectiveCode) {
		return ResponseEntity.ok(bscPerspectiveService.getBscPerspectiveByCode(perspectiveCode));
	}

	@PutMapping("/{id}")
	public ResponseEntity<BscPerspectiveDTO> updateBscPerspective(@PathVariable Long id,
			@RequestBody BscPerspectiveDTO dto) {
		log.info("Request to update BSC perspective ID: {}", id);
		return ResponseEntity.ok(bscPerspectiveService.updateBscPerspective(id, dto));
	}

	@PatchMapping("/{id}/deactivate")
	public ResponseEntity<Void> deactivateBscPerspective(@PathVariable Long id) {
		log.info("Request to deactivate BSC perspective ID: {}", id);
		bscPerspectiveService.deactivateBscPerspective(id);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/activate")
	public ResponseEntity<Void> activateBscPerspective(@PathVariable Long id) {
		log.info("Request to activate BSC perspective ID: {}", id);
		bscPerspectiveService.activateBscPerspective(id);
		return ResponseEntity.noContent().build();
	}
}
