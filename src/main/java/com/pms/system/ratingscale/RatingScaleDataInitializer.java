package com.pms.system.ratingscale;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.repository.RatingScaleRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class RatingScaleDataInitializer implements CommandLineRunner {

	private static final Map<String, String> LEGACY_DEFAULT_DESCRIPTIONS = Map.of(
			"GOAL-RATING-1", "Exceeding Expectation",
			"GOAL-RATING-2", "Outstanding",
			"GOAL-RATING-5", "Below Satisfactory");

	private final RatingScaleRepository ratingScaleRepository;

	@Override
	public void run(String... args) {
		List<RatingScale> defaults = List.of(
				createScale(1, "Outstanding"),
				createScale(2, "Exceeding Expectation"),
				createScale(3, "Good"),
				createScale(4, "Satisfactory"),
				createScale(5, "Missing Expectation"));

		for (RatingScale scale : defaults) {
			Optional<RatingScale> existing = ratingScaleRepository.findByRatingCode(scale.getRatingCode());
			if (existing.isEmpty()) {
				ratingScaleRepository.save(scale);
			} else {
				String legacyDescription = LEGACY_DEFAULT_DESCRIPTIONS.get(scale.getRatingCode());
				if (legacyDescription != null && legacyDescription.equals(existing.get().getDescription())) {
					existing.get().setDescription(scale.getDescription());
					ratingScaleRepository.save(existing.get());
				}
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
