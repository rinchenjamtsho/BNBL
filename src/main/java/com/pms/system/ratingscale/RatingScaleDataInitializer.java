package com.pms.system.ratingscale;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.repository.RatingScaleRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class RatingScaleDataInitializer implements CommandLineRunner {

	private final RatingScaleRepository ratingScaleRepository;

	@Override
	public void run(String... args) {
		List<RatingScale> defaults = List.of(
				createScale(1, "Exceeding Expectation"),
				createScale(2, "Outstanding"),
				createScale(3, "Good"),
				createScale(4, "Satisfactory"),
				createScale(5, "Below Satisfactory"));

		for (RatingScale scale : defaults) {
			if (ratingScaleRepository.findByRatingCode(scale.getRatingCode()).isEmpty()) {
				ratingScaleRepository.save(scale);
			}
		}
	}

	private RatingScale createScale(int rating, String description) {
		RatingScale scale = new RatingScale();
		scale.setRatingCode("GOAL-RATING-" + rating);
		scale.setRatingName("Rating " + rating);
		scale.setRatingValue((double) rating);
		scale.setDescription(description);
		scale.setDisplayOrder(rating);
		scale.setActive(true);
		return scale;
	}
}
