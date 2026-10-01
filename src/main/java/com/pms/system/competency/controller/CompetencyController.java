package com.pms.system.competency.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.enums.CompetencyType;
import com.pms.system.pms.entity.Competency;
import com.pms.system.pms.repository.CompetencyRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequestMapping("/competencies")
@RequiredArgsConstructor
@Slf4j
public class CompetencyController {

	private final CompetencyRepository competencyRepository;

	@GetMapping
	public String index() {
		return "redirect:/competencies/all";
	}

	@GetMapping("/all")
	public String competencies(Model model) {
		log.info("Show all competencies");
		List<Competency> competencies = competencyRepository.findAll();
		model.addAttribute("competencies", competencies);
		model.addAttribute("competency", new Competency());
		model.addAttribute("competencyTypes", CompetencyType.values());
		return "competency/competency-list";
	}

	@GetMapping("/form")
	public String showForm(Model model) {
		model.addAttribute("competency", new Competency());
		model.addAttribute("competencyTypes", CompetencyType.values());
		return "competency/competency-form";
	}

	@PostMapping("/save")
	public String save(@ModelAttribute Competency competency, RedirectAttributes redirectAttributes) {
		log.info("Save competency: {}", competency.getCompetencyName());
		competencyRepository.save(competency);
		redirectAttributes.addFlashAttribute("successMessage", "Competency saved successfully!");
		return "redirect:/competencies/all";
	}

	@GetMapping("/edit/{id}")
	public String edit(@PathVariable Long id, Model model) {
		Competency competency = competencyRepository.findById(id).orElse(new Competency());
		model.addAttribute("competency", competency);
		model.addAttribute("competencyTypes", CompetencyType.values());
		return "competency/competency-form";
	}

	@GetMapping("/delete/{id}")
	public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
		log.info("Delete competency: {}", id);
		competencyRepository.deleteById(id);
		redirectAttributes.addFlashAttribute("successMessage", "Competency deleted successfully!");
		return "redirect:/competencies/all";
	}
}
