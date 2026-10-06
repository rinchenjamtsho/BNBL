package com.pms.system.ratingscale.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.repository.RatingScaleRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequestMapping("/rating-scales")
@RequiredArgsConstructor
@Slf4j
public class RatingScaleController {

	private final RatingScaleRepository ratingScaleRepository;

	@GetMapping
	public String index() {
		return "redirect:/rating-scales/all";
	}

	@GetMapping("/all")
	public String ratingScales(Model model) {
		log.info("Show all rating scales");
		List<RatingScale> ratingScales = ratingScaleRepository.findAll().stream()
				.sorted(java.util.Comparator.comparing(RatingScale::getDisplayOrder,
						java.util.Comparator.nullsLast(Integer::compareTo))
						.thenComparing(RatingScale::getRatingValue,
								java.util.Comparator.nullsLast(Double::compareTo)))
				.toList();
		model.addAttribute("ratingScales", ratingScales);
		model.addAttribute("ratingScale", new RatingScale());
		return "ratingscale/rating-scale-list";
	}

	@GetMapping("/form")
	public String showForm(Model model) {
		model.addAttribute("ratingScale", new RatingScale());
		return "ratingscale/rating-scale-form";
	}

	@PostMapping("/save")
	public String save(@ModelAttribute RatingScale ratingScale, RedirectAttributes redirectAttributes) {
		log.info("Save rating scale: {}", ratingScale.getRatingName());
		ratingScaleRepository.save(ratingScale);
		redirectAttributes.addFlashAttribute("successMessage", "Rating scale saved successfully!");
		return "redirect:/rating-scales/all";
	}

	@GetMapping("/edit/{id}")
	public String edit(@PathVariable Long id, Model model) {
		RatingScale ratingScale = ratingScaleRepository.findById(id).orElse(new RatingScale());
		model.addAttribute("ratingScale", ratingScale);
		return "ratingscale/rating-scale-form";
	}

	@GetMapping("/delete/{id}")
	public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
		log.info("Delete rating scale: {}", id);
		ratingScaleRepository.deleteById(id);
		redirectAttributes.addFlashAttribute("successMessage", "Rating scale deleted successfully!");
		return "redirect:/rating-scales/all";
	}
}
