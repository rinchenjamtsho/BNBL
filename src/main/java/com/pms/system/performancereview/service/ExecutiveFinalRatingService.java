package com.pms.system.performancereview.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.ReviewType;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.feedback.service.Feedback360ReportService;
import com.pms.system.goalsheet.GoalAppraiserEligibility;
import com.pms.system.pms.dto.ExecutiveFinalRatingDTO;
import com.pms.system.pms.dto.Feedback360FinalReportDTO;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.systemconfig.service.ExecutiveAppraisalWeightConfiguration;
import com.pms.system.systemconfig.service.SystemConfigService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class ExecutiveFinalRatingService {

	private static final String CORPORATE_SCORECARD_TEMPLATE = "CorporateScorecard_Assessment";
	private static final String RECALCULATION_LOCKED_MESSAGE =
			"Recalculation is locked after supervisor rating submission, sign-off, or convergence.";
	private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
	private static final BigDecimal WEIGHT_TOLERANCE = BigDecimal.valueOf(0.01);

	private final PerformanceReviewRepository performanceReviewRepository;
	private final PerformancePlanRepository performancePlanRepository;
	private final PerformanceCycleRepository performanceCycleRepository;
	private final GoalSheetRepository goalSheetRepository;
	private final GoalRepository goalRepository;
	private final RatingScaleRepository ratingScaleRepository;
	private final EmployeeRepository employeeRepository;
	private final Feedback360ReportService feedback360ReportService;
	private final SystemConfigService systemConfigService;

	@Transactional(readOnly = true)
	public List<ExecutiveFinalRatingDTO> getFinalRatings(Long employeeId) {
		requireExecutive(employeeId);
		String designation = employeeRepository.findDesignationNameByEmployeeId(employeeId).orElse(null);
		List<PerformancePlan> plans = performancePlanRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId);
		List<ExecutiveFinalRatingDTO> rows = new ArrayList<>();
		List<PerformancePlan> plansWithoutYearEndReview = new ArrayList<>();
		List<Long> cyclesWithPlan = new ArrayList<>();
		List<Long> cyclesWithYearEndReview = new ArrayList<>();
		for (PerformancePlan plan : plans) {
			Long cycleId = plan.getPerformanceCycleId();
			if (cycleId != null && !cyclesWithPlan.contains(cycleId)) {
				cyclesWithPlan.add(cycleId);
			}
			var yearEndReview = performanceReviewRepository
					.findByPerformancePlanIdAndReviewType(plan.getId(), ReviewType.YEAR_END);
			if (yearEndReview.isPresent()) {
				PerformanceCycle cycle = performanceCycleRepository.findById(cycleId).orElse(null);
				rows.add(buildRow(plan.getEmployeeId(), cycleId, plan.getPlanTitle(),
						yearEndReview.get(), cycle, designation));
				if (cycleId != null && !cyclesWithYearEndReview.contains(cycleId)) {
					cyclesWithYearEndReview.add(cycleId);
				}
			} else {
				plansWithoutYearEndReview.add(plan);
			}
		}

		List<Long> cyclesWithSyntheticRows = new ArrayList<>();
		for (PerformancePlan plan : plansWithoutYearEndReview) {
			Long cycleId = plan.getPerformanceCycleId();
			if (cycleId == null || cyclesWithYearEndReview.contains(cycleId)
					|| cyclesWithSyntheticRows.contains(cycleId)) {
				continue;
			}
			PerformanceCycle cycle = performanceCycleRepository.findById(cycleId).orElse(null);
			if (cycle != null) {
				rows.add(buildRow(employeeId, cycleId, plan.getPlanTitle(), null, cycle, designation));
				cyclesWithSyntheticRows.add(cycleId);
			}
		}

		for (PerformanceCycle cycle : performanceCycleRepository.findAllByOrderByPerformanceYearDescStartDateDesc()) {
			if (cycle.getId() == null || cyclesWithPlan.contains(cycle.getId())
					|| (!hasActiveIndividualSheet(employeeId, cycle.getId())
							&& !hasActiveCorporateScorecard(cycle.getId()))) {
				continue;
			}
			rows.add(buildRow(employeeId, cycle.getId(), cycle.getCycleName(), null, cycle, designation));
		}
		return rows;
	}

	@Transactional(readOnly = true)
	public List<Feedback360FinalReportDTO> getFinal360Ratings(Long employeeId) {
		requireExecutive(employeeId);
		return feedback360ReportService.getApprovedFinalReportsForEmployee(employeeId);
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
		if (review.getFinalRatingReleasedAt() != null) {
			throw new IllegalStateException("A released final rating cannot be recalculated.");
		}
		if (isCalculationLocked(review)) {
			throw new IllegalStateException(RECALCULATION_LOCKED_MESSAGE);
		}
		PerformanceCycle cycle = performanceCycleRepository.findById(plan.getPerformanceCycleId())
				.orElseThrow(() -> new IllegalStateException("Performance cycle not found for this review."));
		String designation = employeeRepository.findDesignationNameByEmployeeId(employeeId).orElse(null);

		ScoreResult individual = getSheetScore(employeeId, plan.getPerformanceCycleId(), false);
		ScoreResult corporate = getSheetScore(employeeId, plan.getPerformanceCycleId(), true);
		if (individual.score() == null || corporate.score() == null) {
			throw new IllegalStateException("Final rating is not ready: " + scoreIssues(individual, corporate));
		}

		WeightConfiguration weights = getWeightConfiguration(cycle.getPerformanceYear(), designation);
		review.setIndividualGoalsheetScore(individual.score());
		review.setCorporateScore(corporate.score());
		BigDecimal finalScore = calculateFinalScore(individual.score(), corporate.score(), weights);
		review.setIndividualWeightPercent(storedWeight(weights.individualWeightPercent()));
		review.setCorporateWeightPercent(storedWeight(weights.corporateWeightPercent()));
		review.setFinalScore(finalScore);
		performanceReviewRepository.save(review);
	}

	@Transactional(readOnly = true)
	public WeightConfiguration getWeightConfiguration() {
		return toWeightConfiguration(systemConfigService.getExecutiveAppraisalWeightConfiguration());
	}

	private WeightConfiguration getWeightConfiguration(Integer performanceYear, String designation) {
		if (performanceYear == null || designation == null || designation.isBlank()) {
			return getWeightConfiguration();
		}
		return toWeightConfiguration(systemConfigService.getExecutiveAppraisalWeightConfiguration(
				performanceYear, designation));
	}

	private WeightConfiguration toWeightConfiguration(ExecutiveAppraisalWeightConfiguration configuration) {
		return new WeightConfiguration(configuration.individualWeightPercent(), configuration.corporateWeightPercent());
	}

	private ExecutiveFinalRatingDTO buildRow(Long employeeId, Long cycleId, String planTitle,
			PerformanceReview review, PerformanceCycle cycle, String designation) {
		WeightConfiguration weights = getWeightConfiguration(
				cycle == null ? null : cycle.getPerformanceYear(), designation);
		ScoreResult individual = getSheetScore(employeeId, cycleId, false);
		ScoreResult currentCorporate = getSheetScore(employeeId, cycleId, true);
		ScoreResult corporate = currentCorporate;
		boolean inputsReady = cycle != null && individual.score() != null && corporate.score() != null;
		boolean ready = inputsReady;
		BigDecimal individualAppliedWeight = storedWeight(weights.individualWeightPercent());
		BigDecimal corporateAppliedWeight = storedWeight(weights.corporateWeightPercent());
		BigDecimal individualWeighted = individual.score() != null
				? weightedScore(individual.score(), individualAppliedWeight) : null;
		BigDecimal corporateWeighted = corporate.score() != null
				? weightedScore(corporate.score(), corporateAppliedWeight) : null;
		BigDecimal calculatedFinal = ready
				? individualWeighted.add(corporateWeighted).setScale(2, java.math.RoundingMode.HALF_UP) : null;
		String status = cycle == null ? "Performance cycle not found."
				: individual.score() == null || corporate.score() == null ? scoreIssues(individual, corporate)
						: review == null ? "Calculated from goal sheets; no year-end review record to save."
								: "Calculated using "
										+ weights.individualWeightPercent().stripTrailingZeros().toPlainString()
										+ "% individual and "
										+ weights.corporateWeightPercent().stripTrailingZeros().toPlainString()
										+ "% Corporate Scorecard weights.";
		boolean calculationReady = ready;
		boolean finalRatingReleased = review != null && review.getFinalRatingReleasedAt() != null;
		BigDecimal finalScore = calculatedFinal;
		boolean calculationLocked = review != null && !finalRatingReleased && isCalculationLocked(review);
		if (calculationLocked) {
			ready = false;
			status = RECALCULATION_LOCKED_MESSAGE;
		}
		BigDecimal displayedFinalScore = finalRatingReleased || calculationReady
				? finalScore
				: null;

		String displayTitle = planTitle == null || planTitle.isBlank()
				? cycle == null ? null : cycle.getCycleName()
				: planTitle;
		return new ExecutiveFinalRatingDTO(review == null ? null : review.getId(), displayTitle,
				cycle == null ? null : cycle.getCycleName(), cycle == null ? null : cycle.getPerformanceYear(),
				individual.score(), corporate.score(),
				individualAppliedWeight, corporateAppliedWeight,
				individualWeighted, corporateWeighted,
				displayedFinalScore, ready, finalRatingReleased, status);
	}

	private boolean hasActiveIndividualSheet(Long employeeId, Long performanceCycleId) {
		return goalSheetRepository.findByEmployeeIdAndPerformanceCycleId(employeeId, performanceCycleId).stream()
				.anyMatch(sheet -> Boolean.TRUE.equals(sheet.getActive())
						&& !CORPORATE_SCORECARD_TEMPLATE.equals(sheet.getTemplateCode()));
	}

	private boolean hasActiveCorporateScorecard(Long performanceCycleId) {
		return goalSheetRepository.findByPerformanceCycleIdAndTemplateCodeAndActiveTrueOrderByCreatedAtDesc(
				performanceCycleId, CORPORATE_SCORECARD_TEMPLATE).stream()
				.anyMatch(sheet -> Boolean.TRUE.equals(sheet.getActive()));
	}

	private ScoreResult getSheetScore(Long employeeId, Long performanceCycleId, boolean corporate) {
		List<GoalSheet> candidates = corporate
				? goalSheetRepository.findByPerformanceCycleIdAndTemplateCodeAndActiveTrueOrderByCreatedAtDesc(
						performanceCycleId, CORPORATE_SCORECARD_TEMPLATE)
				: goalSheetRepository.findByEmployeeIdAndPerformanceCycleId(employeeId, performanceCycleId);
		List<GoalSheet> sheets = candidates.stream()
				.filter(sheet -> Boolean.TRUE.equals(sheet.getActive()))
				.filter(sheet -> corporate == CORPORATE_SCORECARD_TEMPLATE.equals(sheet.getTemplateCode()))
				.toList();
		if (corporate) {
			List<GoalSheet> approvedResults = sheets.stream()
					.filter(sheet -> sheet.getCorporateResultsApprovedAt() != null)
					.toList();
			if (!approvedResults.isEmpty()) {
				sheets = approvedResults;
			}
		}
		String sheetLabel = corporate ? "Corporate scorecard" : "Individual goalsheet";
		if (sheets.isEmpty()) {
			return new ScoreResult(null, sheetLabel + " not found.");
		}
		if (sheets.size() > 1) {
			return new ScoreResult(null, "More than one active " + sheetLabel.toLowerCase(Locale.ROOT)
					+ " was found for this performance cycle.");
		}

		GoalSheet sheet = sheets.get(0);
		if (!isScorableStatus(sheet.getStatus(), corporate)) {
			String requiredStatus = corporate ? "approved, accepted, or in progress" : "accepted or in progress";
			return new ScoreResult(null, sheetLabel + " must be " + requiredStatus + ".");
		}
		if (corporate && sheet.getCorporateResultsApprovedAt() == null) {
			return new ScoreResult(null, "Corporate Scorecard results must be approved by the Board before appraisal calculation.");
		}
		if (corporate && sheet.getCorporateResultsScore() != null) {
			BigDecimal approvedScore = sheet.getCorporateResultsScore();
			if (approvedScore.compareTo(BigDecimal.ONE) < 0
					|| approvedScore.compareTo(BigDecimal.valueOf(5)) > 0) {
				return new ScoreResult(null, "The approved Corporate Scorecard score is outside the 1 to 5 range.");
			}
			return new ScoreResult(approvedScore, null);
		}
		List<Goal> goals = goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(sheet.getId()).stream()
				.filter(goal -> !Boolean.FALSE.equals(goal.getActive()))
				.toList();
		if (goals.isEmpty()) {
			return new ScoreResult(null, sheetLabel + " has no active goals to rate.");
		}

		BigDecimal totalWeight = BigDecimal.ZERO;
		BigDecimal score = BigDecimal.ZERO;
		List<String> issues = new ArrayList<>();
		for (Goal goal : goals) {
			boolean validWeight = true;
			BigDecimal weight = BigDecimal.ZERO;
			if (goal.getWeightage() == null || !Double.isFinite(goal.getWeightage())
					|| goal.getWeightage() < 0 || goal.getWeightage() > 100) {
				issues.add(goalLabel(goal) + " has an invalid goal weight.");
				validWeight = false;
			} else {
				weight = BigDecimal.valueOf(goal.getWeightage());
				totalWeight = totalWeight.add(weight);
			}
			if (corporate) {
				BigDecimal manualScore = goal.getManualScore();
				if (manualScore == null || manualScore.compareTo(BigDecimal.ONE) < 0
						|| manualScore.compareTo(BigDecimal.valueOf(5)) > 0
						|| manualScore.scale() > 2) {
					issues.add(goalLabel(goal) + " has no valid manual score from 1 to 5.");
					continue;
				}
				if (validWeight) {
					score = score.add(manualScore.multiply(weight)
							.divide(ONE_HUNDRED, 8, java.math.RoundingMode.HALF_UP));
				}
				continue;
			}
			if (goal.getRatingScaleId() == null) {
				issues.add(goalLabel(goal) + " has no rating.");
				continue;
			}
			RatingScale rating = ratingScaleRepository.findById(goal.getRatingScaleId()).orElse(null);
			if (rating == null || !Boolean.TRUE.equals(rating.getActive()) || rating.getRatingValue() == null
					|| !Double.isFinite(rating.getRatingValue()) || rating.getRatingValue() < 1
					|| rating.getRatingValue() > 5) {
				issues.add(goalLabel(goal) + " has a missing or invalid rating.");
				continue;
			}
			if (validWeight) {
				score = score.add(BigDecimal.valueOf(rating.getRatingValue())
						.multiply(weight).divide(ONE_HUNDRED, 8, java.math.RoundingMode.HALF_UP));
			}
		}
		if (totalWeight.subtract(ONE_HUNDRED).abs().compareTo(WEIGHT_TOLERANCE) > 0) {
			issues.add(sheetLabel + " goal weights must total 100 percent.");
		}
		if (!issues.isEmpty()) {
			return new ScoreResult(null, String.join(" ", issues));
		}
		return new ScoreResult(score.setScale(2, java.math.RoundingMode.HALF_UP), null);
	}

	private String goalLabel(Goal goal) {
		return goal.getGoalTitle() == null || goal.getGoalTitle().isBlank()
				? "Goal " + goal.getId()
				: "\"" + goal.getGoalTitle() + "\"";
	}

	private String scoreIssues(ScoreResult individual, ScoreResult corporate) {
		StringJoiner issues = new StringJoiner(" ");
		if (individual.statusMessage() != null) {
			issues.add(individual.statusMessage());
		}
		if (corporate.statusMessage() != null) {
			issues.add(corporate.statusMessage());
		}
		return issues.toString();
	}

	private boolean isScorableStatus(ApplicationStatus status, boolean corporate) {
		return status == ApplicationStatus.ACCEPTED
				|| status == ApplicationStatus.IN_PROGRESS
				|| status == ApplicationStatus.COMPLETION_SUBMITTED
				|| status == ApplicationStatus.COMPLETED
				|| corporate && status == ApplicationStatus.APPROVED;
	}

	private boolean isCalculationLocked(PerformanceReview review) {
		return review.getManagerRating() != null
				|| review.getEmployeeSignedOffAt() != null
				|| review.getSupervisorSignedOffAt() != null
				|| review.getConvergenceFinalizedAt() != null;
	}

	private BigDecimal calculateFinalScore(BigDecimal individual, BigDecimal corporate, WeightConfiguration weights) {
		return weightedScore(individual, weights.individualWeightPercent())
				.add(weightedScore(corporate, weights.corporateWeightPercent()))
				.setScale(2, java.math.RoundingMode.HALF_UP);
	}

	private BigDecimal weightedScore(BigDecimal score, BigDecimal weightPercent) {
		return score.multiply(weightPercent).divide(ONE_HUNDRED, 8, java.math.RoundingMode.HALF_UP);
	}

	private BigDecimal storedWeight(BigDecimal weightPercent) {
		return weightPercent.setScale(6, java.math.RoundingMode.HALF_UP);
	}

	private void requireExecutive(Long employeeId) {
		if (employeeId == null || !employeeRepository.existsById(employeeId)) {
			throw new IllegalArgumentException("Employee profile not found.");
		}
		String designation = employeeRepository.findDesignationNameByEmployeeId(employeeId).orElse(null);
		if (!GoalAppraiserEligibility.isFinalRatingEligible(designation)) {
			throw new IllegalStateException("This page is available only to the CEO, Chiefs, and Directors.");
		}
	}

	private record ScoreResult(BigDecimal score, String statusMessage) {
	}

	public record WeightConfiguration(BigDecimal individualWeightPercent, BigDecimal corporateWeightPercent) {
	}
}
