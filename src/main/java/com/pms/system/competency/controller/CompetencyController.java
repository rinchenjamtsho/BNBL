package com.pms.system.competency.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.enums.CompetencyType;
import com.pms.system.pms.dto.CompetencyDTO;
import com.pms.system.pms.entity.Competency;
import com.pms.system.pms.repository.CompetencyRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@Slf4j
public class CompetencyController {

	private static final String COMPETENCY_MODEL_NAME = "competency";
	private static final String COMPETENCY_TYPES_MODEL_ATTRIBUTE = "competencyTypes";
	private static final String COMPETENCIES_REDIRECT = "redirect:/competencies/all";

	private final CompetencyRepository competencyRepository;

	@GetMapping("/competencies")
	public String index() {
		return COMPETENCIES_REDIRECT;
	}

	@GetMapping("/competencies/all")
	public String competencies(Model model) {
		log.info("Show all competencies");
		List<CompetencyDTO> competencies = competencyRepository.findAll().stream()
				.map(this::toDTO)
				.toList();
		model.addAttribute("competencies", competencies);
		model.addAttribute(COMPETENCY_MODEL_NAME, new CompetencyDTO());
		model.addAttribute(COMPETENCY_TYPES_MODEL_ATTRIBUTE, CompetencyType.values());
		return "competency/competency-list";
	}

	@GetMapping("/competencies/form")
	public String showForm(Model model) {
		model.addAttribute(COMPETENCY_MODEL_NAME, new CompetencyDTO());
		model.addAttribute(COMPETENCY_TYPES_MODEL_ATTRIBUTE, CompetencyType.values());
		return "competency/competency-form";
	}

	@PostMapping("/competencies/save")
	public String save(@ModelAttribute CompetencyDTO competency, RedirectAttributes redirectAttributes) {
		log.info("Save competency: {}", competency.getCompetencyName());
		Competency entity = competency.getId() == null
				? new Competency()
				: competencyRepository.findById(competency.getId()).orElse(new Competency());
		entity.setCompetencyCode(competency.getCompetencyCode());
		entity.setCompetencyName(competency.getCompetencyName());
		entity.setDescription(competency.getDescription());
		entity.setCompetencyType(competency.getCompetencyType());
		entity.setDefaultWeightage(competency.getDefaultWeightage());
		entity.setActive(competency.getActive() == null || competency.getActive());
		competencyRepository.save(entity);
		redirectAttributes.addFlashAttribute("successMessage", "Competency saved successfully!");
		return COMPETENCIES_REDIRECT;
	}

	@GetMapping("/competencies/edit/{id}")
	public String edit(@PathVariable Long id, Model model) {
		CompetencyDTO competency = competencyRepository.findById(id)
				.map(this::toDTO)
				.orElse(new CompetencyDTO());
		model.addAttribute(COMPETENCY_MODEL_NAME, competency);
		model.addAttribute(COMPETENCY_TYPES_MODEL_ATTRIBUTE, CompetencyType.values());
		return "competency/competency-form";
	}

	@GetMapping("/competencies/delete/{id}")
	public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
		log.info("Delete competency: {}", id);
		competencyRepository.deleteById(id);
		redirectAttributes.addFlashAttribute("successMessage", "Competency deleted successfully!");
		return COMPETENCIES_REDIRECT;
	}

	private CompetencyDTO toDTO(Competency entity) {
		return CompetencyDTO.builder()
				.id(entity.getId())
				.competencyCode(entity.getCompetencyCode())
				.competencyName(entity.getCompetencyName())
				.description(entity.getDescription())
				.competencyType(entity.getCompetencyType())
				.defaultWeightage(entity.getDefaultWeightage())
				.active(entity.getActive())
				.build();
	}
}
