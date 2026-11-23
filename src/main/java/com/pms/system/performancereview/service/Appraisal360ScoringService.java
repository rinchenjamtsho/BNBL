package com.pms.system.performancereview.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.feedback.service.Feedback360ReportService;
import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.repository.SystemConfigRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class Appraisal360ScoringService {

	private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
	private static final BigDecimal APPRAISAL_RATING_MIN = BigDecimal.ONE;
	private static final BigDecimal APPRAISAL_RATING_MAX = BigDecimal.valueOf(5);
	private static final BigDecimal FEEDBACK_360_RATING_MIN = BigDecimal.ONE;
	private static final BigDecimal FEEDBACK_360_RATING_MAX = BigDecimal.valueOf(4);

	private final Feedback360ReportService feedback360ReportService;
	private final SystemConfigRepository systemConfigRepository;

	public ScoringResult includeApproved360Score(Long employeeId, int performanceYear, String category,
			BigDecimal baseRating) {
		if (!"director".equals(category) && !"chief".equals(category) && !"branch-manager".equals(category)) {
			throw new IllegalArgumentException("A supported designation category is required for 360 scoring.");
		}
		if (baseRating == null || baseRating.compareTo(BigDecimal.ONE) < 0
				|| baseRating.compareTo(BigDecimal.valueOf(5)) > 0) {
			throw new IllegalArgumentException("The non-360 appraisal rating must be between 1 and 5.");
		}
		String configKey = "appraisal.360." + category + ".weight-percent." + performanceYear;
		BigDecimal weight = getWeight(configKey);
		BigDecimal feedbackRating = feedback360ReportService.getApprovedRating(employeeId, performanceYear);
		BigDecimal appraisalScaleFeedbackRating = toAppraisalScale(feedbackRating);
		BigDecimal remainingWeight = ONE_HUNDRED.subtract(weight);
		BigDecimal combinedRating = baseRating.multiply(remainingWeight)
				.add(appraisalScaleFeedbackRating.multiply(weight))
				.divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
		return new ScoringResult(combinedRating, feedbackRating, appraisalScaleFeedbackRating, weight);
	}

	public static BigDecimal toAppraisalScale(BigDecimal feedbackRating) {
		if (feedbackRating == null || feedbackRating.compareTo(FEEDBACK_360_RATING_MIN) < 0
				|| feedbackRating.compareTo(FEEDBACK_360_RATING_MAX) > 0) {
			throw new IllegalStateException("The approved 360 score must be between 1 and 4.");
		}
		BigDecimal feedbackRange = FEEDBACK_360_RATING_MAX.subtract(FEEDBACK_360_RATING_MIN);
		BigDecimal appraisalRange = APPRAISAL_RATING_MAX.subtract(APPRAISAL_RATING_MIN);
		return APPRAISAL_RATING_MAX.subtract(feedbackRating.subtract(FEEDBACK_360_RATING_MIN)
				.multiply(appraisalRange)
				.divide(feedbackRange, 8, RoundingMode.HALF_UP))
				.setScale(2, RoundingMode.HALF_UP);
	}

	private BigDecimal getWeight(String configKey) {
		SystemConfig config = systemConfigRepository.findByConfigKey(configKey)
				.filter(value -> Boolean.TRUE.equals(value.getActive()))
				.orElseThrow(() -> new IllegalStateException(
						"Create and activate system configuration " + configKey + " before calculating this appraisal."));
		String configuredValue = config.getConfigValue();
		if (configuredValue == null || configuredValue.isBlank()) {
			throw new IllegalStateException("The 360 weight in " + configKey + " is not configured.");
		}
		try {
			BigDecimal weight = new BigDecimal(configuredValue.trim());
			if (weight.signum() <= 0 || weight.compareTo(ONE_HUNDRED) >= 0) {
				throw new IllegalStateException("The 360 weight in " + configKey + " must be greater than 0 and less than 100.");
			}
			return weight;
		} catch (NumberFormatException e) {
			throw new IllegalStateException("The 360 weight in " + configKey + " is not a valid number.", e);
		}
	}

	public static String categoryForTitle(String title) {
		String normalized = title == null ? "" : title.toLowerCase(Locale.ROOT);
		if (normalized.contains("ceo") || normalized.contains("chief executive")) {
			return null;
		}
		if (normalized.contains("director")) {
			return "director";
		}
		if (normalized.contains("branch manager")) {
			return "branch-manager";
		}
		if (normalized.contains("chief")) {
			return "chief";
		}
		return null;
	}

	public record ScoringResult(BigDecimal combinedRating, BigDecimal feedback360Rating,
			BigDecimal feedback360AppraisalRating, BigDecimal feedback360WeightPercent) {
	}
}
