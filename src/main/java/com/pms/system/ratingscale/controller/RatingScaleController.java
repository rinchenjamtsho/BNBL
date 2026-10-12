package com.pms.system.ratingscale.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.RatingScaleRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequestMapping("/rating-scales")
@RequiredArgsConstructor
@Slf4j
public class RatingScaleController {

	private final RatingScaleRepository ratingScaleRepository;
	private final GoalRepository goalRepository;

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
		model.addAttribute("usedRatingScaleIds", ratingScales.stream()
				.filter(scale -> isInUse(scale.getId()))
				.map(RatingScale::getId)
				.collect(java.util.stream.Collectors.toSet()));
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
		if (ratingScale.getRatingValue() == null || ratingScale.getRatingValue() < 1
				|| ratingScale.getRatingValue() > 5
				|| ratingScale.getRatingValue() != Math.rint(ratingScale.getRatingValue())) {
			redirectAttributes.addFlashAttribute("error",
					"Rating values must be whole numbers from 1 to 5.");
			return "redirect:/rating-scales/all";
		}
		if (ratingScale.getId() != null && isInUse(ratingScale.getId())) {
			redirectAttributes.addFlashAttribute("error",
					"A rating scale already used in an appraisal cannot be changed.");
			return "redirect:/rating-scales/all";
		}
		ratingScaleRepository.save(ratingScale);
		redirectAttributes.addFlashAttribute("successMessage", "Rating scale saved successfully!");
		return "redirect:/rating-scales/all";
	}

	@GetMapping("/edit/{id}")
	public String edit(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
		RatingScale ratingScale = ratingScaleRepository.findById(id)
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.NOT_FOUND, "Rating scale not found."));
		if (isInUse(id)) {
			redirectAttributes.addFlashAttribute("error",
					"This rating scale is locked because it is already used in an appraisal.");
			return "redirect:/rating-scales/all";
		}
		model.addAttribute("ratingScale", ratingScale);
		return "ratingscale/rating-scale-form";
	}

	@GetMapping("/delete/{id}")
	public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
		log.info("Delete rating scale: {}", id);
		if (isInUse(id)) {
			redirectAttributes.addFlashAttribute("error",
					"A rating scale used in an appraisal cannot be deleted.");
			return "redirect:/rating-scales/all";
		}
		ratingScaleRepository.deleteById(id);
		redirectAttributes.addFlashAttribute("successMessage", "Rating scale deleted successfully!");
		return "redirect:/rating-scales/all";
	}

	private boolean isInUse(Long ratingScaleId) {
		return goalRepository.existsByRatingScaleId(ratingScaleId)
				|| goalRepository.existsBySelfRatingScaleId(ratingScaleId);
	}
}
