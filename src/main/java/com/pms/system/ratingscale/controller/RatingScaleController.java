package com.pms.system.ratingscale.controller;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.pms.dto.RatingScaleDTO;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.RatingScaleRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@Slf4j
public class RatingScaleController {

	private final RatingScaleRepository ratingScaleRepository;
	private final GoalRepository goalRepository;

	@GetMapping("/rating-scales")
	public String index() {
		return "redirect:/rating-scales/all";
	}

	@GetMapping("/rating-scales/all")
	public String ratingScales(Model model) {
		log.info("Show all rating scales");
		List<RatingScaleDTO> ratingScales = ratingScaleRepository.findAll().stream()
				.sorted(java.util.Comparator.comparing(RatingScale::getDisplayOrder,
						java.util.Comparator.nullsLast(Integer::compareTo))
						.thenComparing(RatingScale::getRatingValue,
								java.util.Comparator.nullsLast(Double::compareTo)))
				.map(this::toDTO)
				.toList();
		model.addAttribute("ratingScales", ratingScales);
		model.addAttribute("usedRatingScaleIds", ratingScales.stream()
				.filter(scale -> isInUse(scale.getId()))
				.map(RatingScaleDTO::getId)
				.collect(java.util.stream.Collectors.toSet()));
		model.addAttribute("ratingScale", new RatingScaleDTO());
		return "ratingscale/rating-scale-list";
	}

	@GetMapping("/rating-scales/form")
	public String showForm(Model model) {
		model.addAttribute("ratingScale", new RatingScaleDTO());
		return "ratingscale/rating-scale-form";
	}

	@PostMapping("/rating-scales/save")
	public String save(@ModelAttribute RatingScaleDTO ratingScale, RedirectAttributes redirectAttributes) {
		log.info("Save rating scale: {}", ratingScale.getRatingName());
		if (ratingScale.getRatingValue() == null || ratingScale.getRatingValue() < 1
				|| ratingScale.getRatingValue() > 5
				|| BigDecimal.valueOf(ratingScale.getRatingValue()).stripTrailingZeros().scale() > 2) {
			redirectAttributes.addFlashAttribute("errorMessage",
					"Rating values must be between 1 and 5, with up to two decimal places.");
			return "redirect:/rating-scales/all";
		}
		if (ratingScale.getId() != null) {
			RatingScale existing = ratingScaleRepository.findById(ratingScale.getId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rating scale not found."));
			if (isInUse(ratingScale.getId())) {
				existing.setDescription(ratingScale.getDescription());
				ratingScaleRepository.save(existing);
				redirectAttributes.addFlashAttribute("successMessage",
						"Rating guideline updated. The score values remain locked because the scale is in use.");
				return "redirect:/rating-scales/all";
			}
		}
		RatingScale entity = ratingScale.getId() == null
				? new RatingScale()
				: ratingScaleRepository.findById(ratingScale.getId()).orElse(new RatingScale());
		entity.setRatingCode(ratingScale.getRatingCode());
		entity.setRatingName(ratingScale.getRatingName());
		entity.setRatingValue(ratingScale.getRatingValue());
		entity.setMinimumScore(ratingScale.getMinimumScore());
		entity.setMaximumScore(ratingScale.getMaximumScore());
		entity.setDescription(ratingScale.getDescription());
		entity.setDisplayOrder(ratingScale.getDisplayOrder());
		entity.setActive(ratingScale.getActive() != null ? ratingScale.getActive() : true);
		ratingScaleRepository.save(entity);
		redirectAttributes.addFlashAttribute("successMessage", "Rating scale saved successfully!");
		return "redirect:/rating-scales/all";
	}

	@GetMapping("/rating-scales/edit/{id}")
	public String edit(@PathVariable Long id, Model model) {
		RatingScaleDTO ratingScale = ratingScaleRepository.findById(id)
				.map(this::toDTO)
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.NOT_FOUND, "Rating scale not found."));
		model.addAttribute("ratingScale", ratingScale);
		model.addAttribute("ratingScaleLockedValues", isInUse(id));
		return "ratingscale/rating-scale-form";
	}

	@GetMapping("/rating-scales/delete/{id}")
	public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
		log.info("Delete rating scale: {}", id);
		if (isInUse(id)) {
			redirectAttributes.addFlashAttribute("errorMessage",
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

	private RatingScaleDTO toDTO(RatingScale entity) {
		return RatingScaleDTO.builder()
				.id(entity.getId())
				.ratingCode(entity.getRatingCode())
				.ratingName(entity.getRatingName())
				.ratingValue(entity.getRatingValue())
				.minimumScore(entity.getMinimumScore())
				.maximumScore(entity.getMaximumScore())
				.description(entity.getDescription())
				.displayOrder(entity.getDisplayOrder())
				.active(entity.getActive())
				.build();
	}
}
