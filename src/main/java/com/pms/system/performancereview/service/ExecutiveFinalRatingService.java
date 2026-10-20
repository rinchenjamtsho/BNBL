package com.pms.system.performancereview.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.ReviewType;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.goalsheet.GoalAppraiserEligibility;
import com.pms.system.pms.dto.ExecutiveFinalRatingDTO;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.pms.repository.SystemConfigRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class ExecutiveFinalRatingService {

	private static final String CORPORATE_SCORECARD_TEMPLATE = "CorporateScorecard_Assessment";
	private static final String INDIVIDUAL_WEIGHT_CONFIG = "appraisal.executive.individual-weight-percent";
	private static final String CORPORATE_WEIGHT_CONFIG = "appraisal.executive.corporate-weight-percent";
	private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
	private static final BigDecimal WEIGHT_TOLERANCE = BigDecimal.valueOf(0.01);

	private final PerformanceReviewRepository performanceReviewRepository;
	private final PerformancePlanRepository performancePlanRepository;
	private final PerformanceCycleRepository performanceCycleRepository;
	private final GoalSheetRepository goalSheetRepository;
	private final GoalRepository goalRepository;
	private final RatingScaleRepository ratingScaleRepository;
	private final SystemConfigRepository systemConfigRepository;
	private final EmployeeRepository employeeRepository;

	@Transactional(readOnly = true)
	public List<ExecutiveFinalRatingDTO> getFinalRatings(Long employeeId) {
		requireExecutive(employeeId);
		WeightConfiguration weights = getWeightConfiguration();
		return performancePlanRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream()
				.flatMap(plan -> performanceReviewRepository
						.findByPerformancePlanIdAndReviewType(plan.getId(), ReviewType.YEAR_END).stream()
						.map(review -> buildRow(plan, review, weights)))
				.toList();
	}

	public void calculateAndSave(Long performanceReviewId, Long employeeId) {
		requireExecutive(employeeId);
		PerformanceReview review = performanceReviewRepository.findById(performanceReviewId)
				.orElseThrow(() -> new IllegalArgumentException("Year-end performance review not found."));
		PerformancePlan plan = performancePlanRepository.findById(review.getPerformancePlanId())
				.orElseThrow(() -> new IllegalStateException("Performance plan not found for this review."));
		if (!employeeId.equals(plan.getEmployeeId()) || review.getReviewType() != ReviewType.YEAR_END) {
			throw new IllegalStateException("You can only calculate your own year-end final rating.");
		}
		if (performanceCycleRepository.findById(plan.getPerformanceCycleId()).isEmpty()) {
			throw new IllegalStateException("Performance cycle not found for this review.");
		}
		if (review.getFinalRatingReleasedAt() != null) {
			throw new IllegalStateException("A released final rating cannot be recalculated.");
		}

		ScoreResult individual = getSheetScore(employeeId, plan.getPerformanceCycleId(), false);
		ScoreResult corporate = getSheetScore(employeeId, plan.getPerformanceCycleId(), true);
		if (individual.score() == null || corporate.score() == null) {
			String reason = individual.score() == null ? individual.statusMessage() : corporate.statusMessage();
			throw new IllegalStateException("Final rating is not ready: " + reason);
		}

		WeightConfiguration weights = getWeightConfiguration();
		review.setIndividualGoalsheetScore(individual.score());
		review.setCorporateScore(corporate.score());
		review.setFinalScore(calculateFinalScore(individual.score(), corporate.score(), weights));
		performanceReviewRepository.save(review);
	}

	@Transactional(readOnly = true)
	public WeightConfiguration getWeightConfiguration() {
		BigDecimal individual = getWeight(INDIVIDUAL_WEIGHT_CONFIG);
		BigDecimal corporate = getWeight(CORPORATE_WEIGHT_CONFIG);
		if (individual.add(corporate).compareTo(ONE_HUNDRED) != 0) {
			throw new IllegalStateException("Executive appraisal weights must total 100 percent.");
		}
		return new WeightConfiguration(individual, corporate);
	}

	private ExecutiveFinalRatingDTO buildRow(PerformancePlan plan, PerformanceReview review,
			WeightConfiguration weights) {
		PerformanceCycle cycle = performanceCycleRepository.findById(plan.getPerformanceCycleId()).orElse(null);
		ScoreResult individual = getSheetScore(plan.getEmployeeId(), plan.getPerformanceCycleId(), false);
		ScoreResult corporate = getSheetScore(plan.getEmployeeId(), plan.getPerformanceCycleId(), true);
		boolean ready = cycle != null && individual.score() != null && corporate.score() != null;
		BigDecimal individualWeighted = individual.score() != null
				? weightedScore(individual.score(), weights.individualWeightPercent()) : null;
		BigDecimal corporateWeighted = corporate.score() != null
				? weightedScore(corporate.score(), weights.corporateWeightPercent()) : null;
		BigDecimal calculatedFinal = ready
				? individualWeighted.add(corporateWeighted).setScale(2, java.math.RoundingMode.HALF_UP) : null;
		BigDecimal finalScore = review.getFinalScore() == null ? calculatedFinal : review.getFinalScore();
		String status = cycle == null ? "Performance cycle not found."
				: individual.score() == null ? individual.statusMessage()
						: corporate.score() == null ? corporate.statusMessage()
								: review.getFinalScore() == null ? "Ready to calculate."
										: "Final rating saved.";

		return new ExecutiveFinalRatingDTO(review.getId(), plan.getPlanTitle(),
				cycle == null ? null : cycle.getCycleName(), cycle == null ? null : cycle.getPerformanceYear(),
				individual.score(), corporate.score(), individualWeighted, corporateWeighted, finalScore, ready,
				review.getFinalRatingReleasedAt() != null, status);
	}

	private ScoreResult getSheetScore(Long employeeId, Long performanceCycleId, boolean corporate) {
		List<GoalSheet> sheets = goalSheetRepository.findByEmployeeIdAndPerformanceCycleId(employeeId, performanceCycleId)
				.stream()
				.filter(sheet -> Boolean.TRUE.equals(sheet.getActive()))
				.filter(sheet -> corporate == CORPORATE_SCORECARD_TEMPLATE.equals(sheet.getTemplateCode()))
				.toList();
		String sheetLabel = corporate ? "Corporate scorecard" : "Individual goalsheet";
		if (sheets.isEmpty()) {
			return new ScoreResult(null, sheetLabel + " not found.");
		}
		if (sheets.size() > 1) {
			return new ScoreResult(null, "More than one active " + sheetLabel.toLowerCase(Locale.ROOT)
					+ " was found for this performance cycle.");
		}

		GoalSheet sheet = sheets.get(0);
		if (!isScorableStatus(sheet.getStatus())) {
			return new ScoreResult(null, sheetLabel + " must be accepted or in progress.");
		}
		List<Goal> goals = goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(sheet.getId()).stream()
				.filter(goal -> !Boolean.FALSE.equals(goal.getActive()))
				.toList();
		if (goals.isEmpty()) {
			return new ScoreResult(null, sheetLabel + " has no active goals to rate.");
		}

		BigDecimal totalWeight = BigDecimal.ZERO;
		BigDecimal score = BigDecimal.ZERO;
		for (Goal goal : goals) {
			if (goal.getWeightage() == null || !Double.isFinite(goal.getWeightage())
					|| goal.getWeightage() < 0 || goal.getWeightage() > 100) {
				return new ScoreResult(null, sheetLabel + " has an invalid goal weight.");
			}
			if (goal.getRatingScaleId() == null) {
				return new ScoreResult(null, sheetLabel + " has unrated goals.");
			}
			RatingScale rating = ratingScaleRepository.findById(goal.getRatingScaleId()).orElse(null);
			if (rating == null || rating.getRatingValue() == null || rating.getRatingValue() < 1
					|| rating.getRatingValue() > 5) {
				return new ScoreResult(null, sheetLabel + " has a missing or invalid goal rating.");
			}
			BigDecimal weight = BigDecimal.valueOf(goal.getWeightage());
			totalWeight = totalWeight.add(weight);
			score = score.add(BigDecimal.valueOf(rating.getRatingValue())
					.multiply(weight).divide(ONE_HUNDRED, 8, java.math.RoundingMode.HALF_UP));
		}
		if (totalWeight.subtract(ONE_HUNDRED).abs().compareTo(WEIGHT_TOLERANCE) > 0) {
			return new ScoreResult(null, sheetLabel + " goal weights must total 100 percent.");
		}
		return new ScoreResult(score.setScale(2, java.math.RoundingMode.HALF_UP), null);
	}

	private boolean isScorableStatus(ApplicationStatus status) {
		return status == ApplicationStatus.ACCEPTED
				|| status == ApplicationStatus.IN_PROGRESS
				|| status == ApplicationStatus.COMPLETION_SUBMITTED
				|| status == ApplicationStatus.COMPLETED;
	}

	private BigDecimal calculateFinalScore(BigDecimal individual, BigDecimal corporate, WeightConfiguration weights) {
		return weightedScore(individual, weights.individualWeightPercent())
				.add(weightedScore(corporate, weights.corporateWeightPercent()))
				.setScale(2, java.math.RoundingMode.HALF_UP);
	}

	private BigDecimal weightedScore(BigDecimal score, BigDecimal weightPercent) {
		return score.multiply(weightPercent).divide(ONE_HUNDRED, 8, java.math.RoundingMode.HALF_UP);
	}

	private BigDecimal getWeight(String key) {
		SystemConfig config = systemConfigRepository.findByConfigKey(key)
				.filter(value -> Boolean.TRUE.equals(value.getActive()))
				.orElseThrow(() -> new IllegalStateException("Missing active executive rating weight: " + key));
		try {
			BigDecimal weight = new BigDecimal(config.getConfigValue());
			if (weight.signum() < 0 || weight.compareTo(ONE_HUNDRED) > 0) {
				throw new IllegalStateException("Executive rating weight must be between 0 and 100: " + key);
			}
			return weight;
		} catch (NumberFormatException e) {
			throw new IllegalStateException("Executive rating weight is not a number: " + key, e);
		}
	}

	private void requireExecutive(Long employeeId) {
		if (employeeId == null || !employeeRepository.existsById(employeeId)) {
			throw new IllegalArgumentException("Employee profile not found.");
		}
		String designation = employeeRepository.findDesignationNameByEmployeeId(employeeId).orElse(null);
		if (!GoalAppraiserEligibility.isExecutive(designation)) {
			throw new IllegalStateException("This page is available only to the CEO and Directors.");
		}
	}

	private record ScoreResult(BigDecimal score, String statusMessage) {
	}

	public record WeightConfiguration(BigDecimal individualWeightPercent, BigDecimal corporateWeightPercent) {
	}
}
