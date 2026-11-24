package com.pms.system.ratingscale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.repository.RatingScaleRepository;

@ExtendWith(MockitoExtension.class)
class RatingScaleDataInitializerTest {

	@Mock
	private RatingScaleRepository ratingScaleRepository;

	@InjectMocks
	private RatingScaleDataInitializer initializer;

	@Test
	void seedsRatingDescriptionsInTheBnBOrder() {
		when(ratingScaleRepository.findByRatingCode("GOAL-RATING-1")).thenReturn(Optional.empty());
		when(ratingScaleRepository.findByRatingCode("GOAL-RATING-2")).thenReturn(Optional.empty());
		when(ratingScaleRepository.findByRatingCode("GOAL-RATING-3")).thenReturn(Optional.empty());
		when(ratingScaleRepository.findByRatingCode("GOAL-RATING-4")).thenReturn(Optional.empty());
		when(ratingScaleRepository.findByRatingCode("GOAL-RATING-5")).thenReturn(Optional.empty());

		initializer.run();

		ArgumentCaptor<RatingScale> scaleCaptor = ArgumentCaptor.forClass(RatingScale.class);
		verify(ratingScaleRepository, org.mockito.Mockito.times(5)).save(scaleCaptor.capture());
		assertEquals("Outstanding", scaleCaptor.getAllValues().get(0).getDescription());
		assertEquals("Exceeding Expectation", scaleCaptor.getAllValues().get(1).getDescription());
		assertEquals("Good", scaleCaptor.getAllValues().get(2).getDescription());
		assertEquals("Satisfactory", scaleCaptor.getAllValues().get(3).getDescription());
		assertEquals("Missing Expectation", scaleCaptor.getAllValues().get(4).getDescription());
	}

	@Test
	void correctsOnlyKnownLegacyDefaultsAndPreservesCustomGuidelines() {
		RatingScale ratingOne = scale("GOAL-RATING-1", "Exceeding Expectation");
		RatingScale ratingTwo = scale("GOAL-RATING-2", "Outstanding");
		RatingScale customRatingThree = scale("GOAL-RATING-3", "Approved custom guideline");
		RatingScale ratingFour = scale("GOAL-RATING-4", "Satisfactory");
		RatingScale ratingFive = scale("GOAL-RATING-5", "Below Satisfactory");
		when(ratingScaleRepository.findByRatingCode("GOAL-RATING-1")).thenReturn(Optional.of(ratingOne));
		when(ratingScaleRepository.findByRatingCode("GOAL-RATING-2")).thenReturn(Optional.of(ratingTwo));
		when(ratingScaleRepository.findByRatingCode("GOAL-RATING-3")).thenReturn(Optional.of(customRatingThree));
		when(ratingScaleRepository.findByRatingCode("GOAL-RATING-4")).thenReturn(Optional.of(ratingFour));
		when(ratingScaleRepository.findByRatingCode("GOAL-RATING-5")).thenReturn(Optional.of(ratingFive));

		initializer.run();

		assertEquals("Outstanding", ratingOne.getDescription());
		assertEquals("Exceeding Expectation", ratingTwo.getDescription());
		assertEquals("Approved custom guideline", customRatingThree.getDescription());
		assertEquals("Missing Expectation", ratingFive.getDescription());
		verify(ratingScaleRepository).save(ratingOne);
		verify(ratingScaleRepository).save(ratingTwo);
		verify(ratingScaleRepository).save(ratingFive);
		verify(ratingScaleRepository, never()).save(customRatingThree);
		verify(ratingScaleRepository, never()).save(ratingFour);
	}

	private RatingScale scale(String code, String description) {
		RatingScale scale = new RatingScale();
		scale.setRatingCode(code);
		scale.setRatingName(code);
		scale.setDescription(description);
		return scale;
	}
}
