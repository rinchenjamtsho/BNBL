package com.pms.system.keyresult.controller;

import java.util.List;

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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.keyresult.service.KeyResultService;
import com.pms.system.pms.dto.KeyResultDTO;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.repository.GoalRepository;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@RequestMapping("/key-results")
@Slf4j
public class KeyResultController {

	private final KeyResultService keyResultService;
	private final GoalRepository goalRepository;

	private static String DISPLAY_KEY_RESULT_FORM = "keyresult/key-result-form";
	private static String DISPLAY_KEY_RESULT_LIST = "keyresult/key-result-list";

	@GetMapping
	public String index() {
		return "redirect:/key-results/all";
	}

	@GetMapping("/form")
	public String showKeyResultForm(Model model) {
		log.info("Get the key result form");
		KeyResultDTO keyResult = new KeyResultDTO();
		model.addAttribute("keyResult", keyResult);
		model.addAttribute("goals", goalRepository.findAll());
		return DISPLAY_KEY_RESULT_FORM;
	}

	@PostMapping("/save")
	public String saveKeyResult(@Valid @ModelAttribute("keyResult") KeyResultDTO keyResultDTO, BindingResult result,
			RedirectAttributes redirectAttributes) {

		if (result.hasErrors()) {
			log.info("error happened");
			redirectAttributes.addFlashAttribute("error", "There was some error encountered, try again!.");
			return DISPLAY_KEY_RESULT_FORM;
		}

		if (keyResultDTO.getId() == null) {
			keyResultService.createKeyResult(keyResultDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Key result created successfully.");
		} else {
			keyResultService.updateKeyResult(keyResultDTO.getId(), keyResultDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Key result updated successfully.");
		}

		return "redirect:/key-results/form";
	}

	@GetMapping("/all")
	public String showAllKeyResults(Model model) {
		log.info("Show all key results");
		List<KeyResultDTO> keyResults = keyResultService.getAllKeyResults();
		model.addAttribute("keyResults", keyResults);
		return DISPLAY_KEY_RESULT_LIST;
	}

	@GetMapping("/edit/{id}")
	public String editKeyResult(@PathVariable Long id, Model model) {
		KeyResultDTO keyResult = keyResultService.getKeyResultById(id);
		model.addAttribute("keyResult", keyResult);
		model.addAttribute("goals", goalRepository.findAll());
		return DISPLAY_KEY_RESULT_FORM;
	}

	@GetMapping("/code/{keyResultCode}")
	public ResponseEntity<KeyResultDTO> getKeyResultByCode(@PathVariable String keyResultCode) {
		return ResponseEntity.ok(keyResultService.getKeyResultByCode(keyResultCode));
	}

	@GetMapping("/goal/{goalId}")
	public ResponseEntity<List<KeyResultDTO>> getByGoalId(@PathVariable Long goalId) {
		return ResponseEntity.ok(keyResultService.getByGoalId(goalId));
	}

	@GetMapping("/achieved")
	public ResponseEntity<List<KeyResultDTO>> getAchievedKeyResults() {
		return ResponseEntity.ok(keyResultService.getAchievedKeyResults());
	}

	@PutMapping("/{id}")
	public ResponseEntity<KeyResultDTO> updateKeyResult(@PathVariable Long id, @RequestBody KeyResultDTO dto) {
		log.info("Request to update key result ID: {}", id);
		return ResponseEntity.ok(keyResultService.updateKeyResult(id, dto));
	}

	@PatchMapping("/{id}/current-value")
	public ResponseEntity<Void> updateCurrentValue(@PathVariable Long id, @RequestParam Double currentValue) {
		log.info("Request to update key result current value ID: {}", id);
		keyResultService.updateCurrentValue(id, currentValue);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/achieved")
	public ResponseEntity<Void> markAsAchieved(@PathVariable Long id) {
		log.info("Request to mark key result as achieved ID: {}", id);
		keyResultService.markAsAchieved(id);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteKeyResult(@PathVariable Long id) {
		log.info("Request to delete key result ID: {}", id);
		keyResultService.deleteKeyResult(id);
		return ResponseEntity.noContent().build();
	}
}
