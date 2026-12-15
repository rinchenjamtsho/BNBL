package com.pms.system.ratingscale.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.RatingScaleRepository;

class RatingScaleControllerTest {

	@Test
	void acceptsDecimalRatingValues() {
		RatingScaleRepository ratingScaleRepository = mock(RatingScaleRepository.class);
		RatingScaleController controller = new RatingScaleController(ratingScaleRepository, mock(GoalRepository.class));
		RatingScale scale = scale(null, 2.3);
		RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();

		String view = controller.save(scale, redirect);

		assertEquals("redirect:/rating-scales/all", view);
		assertEquals("Rating scale saved successfully!", redirect.getFlashAttributes().get("successMessage"));
		verify(ratingScaleRepository).save(scale);
	}

	@Test
	void invalidRatingValueUsesPopupErrorFlashAttribute() {
		RatingScaleController controller = new RatingScaleController(mock(RatingScaleRepository.class),
				mock(GoalRepository.class));
		RatingScale scale = scale(null, 5.5);
		RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();

		assertEquals("redirect:/rating-scales/all", controller.save(scale, redirect));

		assertEquals("Rating values must be between 1 and 5, with up to two decimal places.",
				redirect.getFlashAttributes().get("errorMessage"));
	}

	@Test
	void inUseRatingScaleDeleteUsesPopupErrorFlashAttribute() {
		RatingScaleRepository ratingScaleRepository = mock(RatingScaleRepository.class);
		GoalRepository goalRepository = mock(GoalRepository.class);
		when(goalRepository.existsByRatingScaleId(5L)).thenReturn(true);
		RatingScaleController controller = new RatingScaleController(ratingScaleRepository, goalRepository);
		RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();

		assertEquals("redirect:/rating-scales/all", controller.delete(5L, redirect));

		assertEquals("A rating scale used in an appraisal cannot be deleted.",
				redirect.getFlashAttributes().get("errorMessage"));
		verify(ratingScaleRepository, never()).deleteById(5L);
	}

	@Test
	void allowsGuidelineUpdatesButPreservesScoresForScalesAlreadyUsed() {
		RatingScaleRepository ratingScaleRepository = mock(RatingScaleRepository.class);
		GoalRepository goalRepository = mock(GoalRepository.class);
		RatingScaleController controller = new RatingScaleController(ratingScaleRepository, goalRepository);
		RatingScale existing = scale(5L, 3.0);
		existing.setRatingName("Meets expectations");
		existing.setDescription("Old guideline");
		RatingScale submitted = scale(5L, 2.3);
		submitted.setRatingName("Changed score");
		submitted.setDescription("Updated guideline");
		when(ratingScaleRepository.findById(5L)).thenReturn(Optional.of(existing));
		when(goalRepository.existsByRatingScaleId(5L)).thenReturn(true);

		controller.save(submitted, new RedirectAttributesModelMap());

		verify(ratingScaleRepository).save(existing);
		assertEquals(3.0, existing.getRatingValue());
		assertEquals("Meets expectations", existing.getRatingName());
		assertEquals("Updated guideline", existing.getDescription());
		verify(ratingScaleRepository, never()).save(submitted);
	}

	@Test
	void exposesUsedScaleStateToEditForm() {
		RatingScaleRepository ratingScaleRepository = mock(RatingScaleRepository.class);
		GoalRepository goalRepository = mock(GoalRepository.class);
		RatingScale scale = scale(5L, 3.0);
		when(ratingScaleRepository.findById(5L)).thenReturn(Optional.of(scale));
		when(goalRepository.existsByRatingScaleId(5L)).thenReturn(true);
		ExtendedModelMap model = new ExtendedModelMap();

		assertEquals("ratingscale/rating-scale-form", new RatingScaleController(ratingScaleRepository,
				goalRepository).edit(5L, model));
		assertEquals(true, model.getAttribute("ratingScaleLockedValues"));
	}

	private RatingScale scale(Long id, double value) {
		RatingScale scale = new RatingScale();
		scale.setId(id);
		scale.setRatingCode("SCALE-" + value);
		scale.setRatingName("Rating " + value);
		scale.setRatingValue(value);
		scale.setActive(true);
		return scale;
	}
}
