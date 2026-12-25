package com.pms.system.calibration.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.enums.CalibrationStatus;
import com.pms.system.pms.entity.Calibration;
import com.pms.system.pms.repository.CalibrationRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequestMapping("/calibration")
@RequiredArgsConstructor
@Slf4j
public class CalibrationController {

	private final CalibrationRepository calibrationRepository;

	@GetMapping
	public String index() {
		return "redirect:/calibration/all";
	}

	@GetMapping("/all")
	public String calibration(Model model) {
		log.info("Show all calibrations");
		List<Calibration> calibrations = calibrationRepository.findAll();
		model.addAttribute("calibrations", calibrations);
		model.addAttribute("calibration", new Calibration());
		model.addAttribute("statuses", CalibrationStatus.values());
		return "calibration/calibration-list";
	}

	@GetMapping("/form")
	public String showForm(Model model) {
		model.addAttribute("calibration", new Calibration());
		model.addAttribute("statuses", CalibrationStatus.values());
		return "calibration/calibration-form";
	}

	@PostMapping("/save")
	public String save(@ModelAttribute Calibration calibration, RedirectAttributes redirectAttributes) {
		log.info("Save calibration");
		calibrationRepository.save(calibration);
		redirectAttributes.addFlashAttribute("successMessage", "Calibration saved successfully!");
		return "redirect:/calibration/all";
	}

	@GetMapping("/edit/{id}")
	public String edit(@PathVariable Long id, Model model) {
		Calibration calibration = calibrationRepository.findById(id).orElse(new Calibration());
		model.addAttribute("calibration", calibration);
		model.addAttribute("statuses", CalibrationStatus.values());
		return "calibration/calibration-form";
	}

	@GetMapping("/delete/{id}")
	public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
		log.info("Delete calibration: {}", id);
		calibrationRepository.deleteById(id);
		redirectAttributes.addFlashAttribute("successMessage", "Calibration deleted successfully!");
		return "redirect:/calibration/all";
	}
}
