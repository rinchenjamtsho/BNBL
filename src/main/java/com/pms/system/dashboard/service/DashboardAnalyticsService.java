package com.pms.system.dashboard.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.pms.system.analytics.service.AnalyticsMeasure;
import com.pms.system.analytics.service.AnalyticsMeasureConfigurationService.MeasureOption;
import com.pms.system.dashboard.service.DashboardService.DashboardFilters;
import com.pms.system.dashboard.service.DashboardService.FeedbackTrend;
import com.pms.system.dashboard.service.DashboardService.RatingCount;
import com.pms.system.dashboard.service.DashboardService.SelectedMeasure;
import com.pms.system.dashboard.service.DashboardService.StageAnalysis;
import com.pms.system.dashboard.service.DashboardService.StageDuration;
import com.pms.system.enums.ApplicationStatus;
import com.pms.system.pms.entity.Feedback;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class DashboardAnalyticsService {

	private static final ZoneId BUSINESS_TIME_ZONE = ZoneId.of("Asia/Thimphu");
	private static final String APPRAISAL_ENTITY = "appraisal";

	private final PerformancePlanRepository performancePlanRepository;
	private final PerformanceReviewRepository performanceReviewRepository;
	private final FeedbackRepository feedbackRepository;

	DashboardAnalytics analyze(AnalyticsInput input) {
		List<PerformancePlan> plans = eligiblePerformancePlans(input.filters(), input.visibleEmployeeIds(),
				input.visibleSheets(), input.allCycles());
		List<FeedbackTrend> feedbackTrends = feedbackTrends(input.filters(), input.visibleEmployeeIds(),
				input.visibleSheets(), input.cyclesById(), input.asOfDate());
		SelectedMeasure selectedMeasure = selectedMeasure(input.filters(), plans, input.goals(),
				feedbackTrends, input.measureOptions());
		StageAnalysis stageAnalysis = stageAnalysis(input.filters(), input.visibleSheets(), plans);
		return new DashboardAnalytics(feedbackTrends, selectedMeasure, stageAnalysis);
	}

	private List<FeedbackTrend> feedbackTrends(DashboardFilters filters, Set<Long> visibleEmployeeIds,
			List<GoalSheet> visibleSheets, Map<Long, PerformanceCycle> cyclesById, LocalDate asOfDate) {
		FeedbackTrendWindow window = feedbackTrendWindow(filters, cyclesById, asOfDate);
		if (window == null) {
			return List.of();
		}

		Set<Long> recipientIds = new java.util.HashSet<>(visibleEmployeeIds);
		if (filters.cycleId() != null || filters.status() != null) {
			Set<Long> matchingSheetRecipients = visibleSheets.stream()
					.map(GoalSheet::getEmployeeId)
					.filter(Objects::nonNull)
					.collect(Collectors.toSet());
			recipientIds.retainAll(matchingSheetRecipients);
		}
		if (recipientIds.isEmpty()) {
			return List.of();
		}

		LocalDateTime start = window.startDate().atStartOfDay(BUSINESS_TIME_ZONE).toLocalDateTime();
		LocalDateTime endExclusive = window.endDate().plusDays(1)
				.atStartOfDay(BUSINESS_TIME_ZONE).toLocalDateTime();
		Map<YearMonth, FeedbackTrendAccumulator> monthly = new TreeMap<>();
		YearMonth firstMonth = YearMonth.from(window.startDate());
		YearMonth lastMonth = YearMonth.from(window.endDate());
		long monthCount = ChronoUnit.MONTHS.between(firstMonth, lastMonth) + 1;
		if (monthCount <= 120) {
			for (YearMonth month = firstMonth; !month.isAfter(lastMonth); month = month.plusMonths(1)) {
				monthly.put(month, new FeedbackTrendAccumulator());
			}
		}

		feedbackRepository.findByEmployeeIdInAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
				recipientIds.stream().sorted().toList(), start, endExclusive).stream()
				.filter(feedback -> feedback.getEmployeeId() != null
						&& recipientIds.contains(feedback.getEmployeeId()))
				.filter(feedback -> feedback.getCreatedAt() != null
						&& !feedback.getCreatedAt().isBefore(start)
						&& feedback.getCreatedAt().isBefore(endExclusive))
				.filter(feedback -> !Boolean.TRUE.equals(feedback.getIsAnonymous())
						&& !"360".equalsIgnoreCase(feedback.getFeedbackSource()))
				.forEach(feedback -> monthly.computeIfAbsent(YearMonth.from(feedback.getCreatedAt()),
						ignored -> new FeedbackTrendAccumulator()).add(feedback));

		return monthly.entrySet().stream()
				.map(entry -> entry.getValue().toTrend(entry.getKey()))
				.toList();
	}

	private FeedbackTrendWindow feedbackTrendWindow(DashboardFilters filters,
			Map<Long, PerformanceCycle> cyclesById, LocalDate asOfDate) {
		PerformanceCycle cycle = filters.cycleId() == null ? null : cyclesById.get(filters.cycleId());
		LocalDate start = cycle == null ? null : cycle.getStartDate();
		LocalDate end = cycle == null ? null : cycle.getEndDate();
		if (filters.fromDate() != null && (start == null || filters.fromDate().isAfter(start))) {
			start = filters.fromDate();
		}
		if (filters.toDate() != null && (end == null || filters.toDate().isBefore(end))) {
			end = filters.toDate();
		}
		if (start == null && end == null) {
			end = asOfDate;
			start = YearMonth.from(end).minusMonths(11).atDay(1);
		} else if (start == null) {
			start = YearMonth.from(end).minusMonths(11).atDay(1);
		} else if (end == null) {
			end = asOfDate;
		}
		return start.isAfter(end) ? null : new FeedbackTrendWindow(start, end);
	}

	private List<PerformancePlan> eligiblePerformancePlans(DashboardFilters filters, Set<Long> employeeIds,
			List<GoalSheet> visibleSheets, List<PerformanceCycle> allCycles) {
		if (filters.measure() == null || employeeIds.isEmpty()) {
			return List.of();
		}
		Map<Long, PerformanceCycle> eligibleCycles = allCycles.stream()
				.filter(cycle -> filters.cycleId() == null || filters.cycleId().equals(cycle.getId()))
				.filter(cycle -> DashboardService.overlapsDateFilter(cycle, filters))
				.filter(cycle -> cycle.getId() != null)
				.collect(Collectors.toMap(PerformanceCycle::getId, Function.identity(), (first, second) -> first));
		if (eligibleCycles.isEmpty()) {
			return List.of();
		}

		List<PerformancePlan> plans = performancePlanRepository.findByEmployeeIdInAndPerformanceCycleIdIn(
				employeeIds, eligibleCycles.keySet());
		plans = plans.stream()
				.filter(plan -> employeeIds.contains(plan.getEmployeeId())
						&& eligibleCycles.containsKey(plan.getPerformanceCycleId()))
				.toList();
		if (filters.status() != null) {
			Set<EmployeeCycle> visiblePairs = visibleSheets.stream()
					.map(sheet -> new EmployeeCycle(sheet.getEmployeeId(), sheet.getPerformanceCycleId()))
					.collect(Collectors.toSet());
			plans = plans.stream()
					.filter(plan -> visiblePairs.contains(new EmployeeCycle(plan.getEmployeeId(),
							plan.getPerformanceCycleId())))
					.toList();
		}
		return plans;
	}

	private SelectedMeasure selectedMeasure(DashboardFilters filters, List<PerformancePlan> plans,
			List<Goal> goals, List<FeedbackTrend> feedbackTrends, List<MeasureOption> measureOptions) {
		AnalyticsMeasure measure = AnalyticsMeasure.valueOf(filters.measure());
		String label = measureOptions.stream().filter(option -> option.key().equals(measure.name()))
				.map(MeasureOption::label).findFirst().orElseThrow(() ->
						new IllegalStateException("The selected analytics measure has no active definition."));
		if (measure == AnalyticsMeasure.GOAL_COUNT) {
			long count = goals.size();
			return new SelectedMeasure(measure.name(), label, count + " goals", count, List.of());
		}
		if (measure == AnalyticsMeasure.GOAL_COMPLETION_AVERAGE) {
			List<Double> completionValues = goals.stream().map(Goal::getProgressPercentage)
					.filter(Objects::nonNull).filter(Double::isFinite).toList();
			double average = completionValues.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
			return new SelectedMeasure(measure.name(), label, round(average) + "%", completionValues.size(),
					List.of());
		}
		if (measure == AnalyticsMeasure.FEEDBACK_COUNT) {
			long count = feedbackTrends.stream().mapToLong(FeedbackTrend::feedbackCount).sum();
			return new SelectedMeasure(measure.name(), label, count + " feedback entries", count, List.of());
		}

		List<Long> planIds = plans.stream().map(PerformancePlan::getId).filter(Objects::nonNull).toList();
		List<BigDecimal> releasedRatings = planIds.isEmpty() ? List.of()
				: performanceReviewRepository.findByPerformancePlanIdInAndFinalRatingReleasedAtIsNotNull(planIds)
						.stream()
						.filter(review -> review.getFinalRatingReleasedAt() != null)
						.map(PerformanceReview::getConvergedRating)
						.filter(Objects::nonNull)
						.filter(rating -> rating.compareTo(BigDecimal.ONE) >= 0
								&& rating.compareTo(BigDecimal.valueOf(5)) <= 0)
						.toList();
		SelectedMeasure summarized = summarizeMeasure(measure, releasedRatings);
		return new SelectedMeasure(summarized.key(), label, summarized.value(),
				summarized.recordCount(), summarized.distribution());
	}

	private StageAnalysis stageAnalysis(DashboardFilters filters, List<GoalSheet> visibleSheets,
			List<PerformancePlan> plans) {
		if (filters.measure() == null) {
			return emptyStageAnalysis();
		}
		List<StageDuration> durations = new ArrayList<>();
		addStageDuration(durations, "Goal sheet preparation", visibleSheets.stream()
				.filter(sheet -> sheet.getStatus() != ApplicationStatus.CANCELLED)
				.map(sheet -> elapsedDays(sheet.getCreatedAt(), sheet.getSubmittedAt(),
						"goal sheet", sheet.getId())));
		addStageDuration(durations, "Goal sheet approval", visibleSheets.stream()
				.filter(sheet -> sheet.getStatus() != ApplicationStatus.CANCELLED)
				.map(sheet -> elapsedDays(sheet.getSubmittedAt(), sheet.getApprovedAt(),
						"goal sheet", sheet.getId())));

		List<Long> planIds = plans.stream().map(PerformancePlan::getId).filter(Objects::nonNull).toList();
		if (!planIds.isEmpty()) {
			List<PerformanceReview> reviews = performanceReviewRepository.findByPerformancePlanIdIn(planIds).stream()
					.filter(review -> planIds.contains(review.getPerformancePlanId()))
					.toList();
			addStageDuration(durations, "Appraisal preparation and sign-off", reviews.stream()
					.map(review -> elapsedDays(review.getCreatedAt(), review.getEmployeeSignedOffAt(),
							APPRAISAL_ENTITY, review.getId())));
			addStageDuration(durations, "Supervisor sign-off", reviews.stream()
					.map(review -> elapsedDays(review.getEmployeeSignedOffAt(), review.getSupervisorSignedOffAt(),
							APPRAISAL_ENTITY, review.getId())));
			addStageDuration(durations, "Final rating release", reviews.stream()
					.map(review -> elapsedDays(review.getSupervisorSignedOffAt(), review.getFinalRatingReleasedAt(),
							APPRAISAL_ENTITY, review.getId())));
		}

		durations.sort(Comparator.comparingDouble(StageDuration::averageDays).reversed()
				.thenComparing(StageDuration::stageName, String.CASE_INSENSITIVE_ORDER));
		if (durations.isEmpty()) {
			return emptyStageAnalysis();
		}
		StageDuration bottleneck = durations.get(0);
		return new StageAnalysis(bottleneck.stageName(), bottleneck.averageDays(), List.copyOf(durations));
	}

	private void addStageDuration(List<StageDuration> stageDurations, String stageName,
			java.util.stream.Stream<Double> samples) {
		List<Double> validSamples = samples.filter(Objects::nonNull).toList();
		if (!validSamples.isEmpty()) {
			double averageDays = validSamples.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
			stageDurations.add(new StageDuration(stageName, roundHundredths(averageDays), validSamples.size()));
		}
	}

	private Double elapsedDays(LocalDateTime start, LocalDateTime end, String recordType, Long recordId) {
		if (start == null || end == null) {
			return null;
		}
		if (end.isBefore(start)) {
			log.warn("Ignoring negative {} stage duration for record {}.", recordType, recordId);
			return null;
		}
		return Duration.between(start.atOffset(ZoneOffset.UTC), end.atOffset(ZoneOffset.UTC)).toSeconds() / 86_400.0;
	}

	private static SelectedMeasure summarizeMeasure(AnalyticsMeasure measure, List<BigDecimal> ratings) {
		BigDecimal sum = ratings.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
		long count = ratings.size();
		String label;
		String value;
		List<RatingCount> distribution = List.of();
		if (measure == AnalyticsMeasure.DISTRIBUTION) {
			Map<BigDecimal, Long> counts = ratings.stream()
					.map(BigDecimal::stripTrailingZeros)
					.collect(Collectors.groupingBy(Function.identity(), TreeMap::new, Collectors.counting()));
			distribution = counts.entrySet().stream()
					.map(entry -> new RatingCount(entry.getKey().doubleValue(),
							entry.getKey().toPlainString(), entry.getValue()))
					.toList();
		}
		switch (measure) {
		case COUNT -> {
			label = "Released appraisal count";
			value = Long.toString(count);
		}
		case SUM -> {
			label = "Sum of released final ratings";
			value = sum.stripTrailingZeros().toPlainString();
		}
		case DISTRIBUTION -> {
			label = "Released appraisal rating distribution";
			value = count + " released ratings";
		}
		case GOAL_COMPLETION_AVERAGE -> {
			label = AnalyticsMeasure.GOAL_COMPLETION_AVERAGE.defaultLabel();
			value = "0%";
		}
		case GOAL_COUNT -> {
			label = AnalyticsMeasure.GOAL_COUNT.defaultLabel();
			value = "0 goals";
		}
		case FEEDBACK_COUNT -> {
			label = AnalyticsMeasure.FEEDBACK_COUNT.defaultLabel();
			value = "0 feedback entries";
		}
		case AVERAGE -> {
			label = "Average released appraisal rating";
			value = count == 0 ? "0" : sum.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP)
					.stripTrailingZeros().toPlainString();
		}
		default -> throw new IllegalStateException("Unsupported analytics measure.");
		}
		return new SelectedMeasure(measure.name(), label, value, count, distribution);
	}

	private static StageAnalysis emptyStageAnalysis() {
		return new StageAnalysis("", 0.0, List.of());
	}

	private static double round(double value) {
		return Math.round(value * 10.0) / 10.0;
	}

	private static double roundHundredths(double value) {
		return Math.round(value * 100.0) / 100.0;
	}

	public record DashboardAnalytics(List<FeedbackTrend> feedbackTrends,
			SelectedMeasure selectedMeasure, StageAnalysis stageAnalysis) {
	}

	record AnalyticsInput(DashboardFilters filters, Set<Long> visibleEmployeeIds,
			List<GoalSheet> visibleSheets, List<PerformanceCycle> allCycles,
			Map<Long, PerformanceCycle> cyclesById, List<Goal> goals,
			List<MeasureOption> measureOptions, LocalDate asOfDate) {
	}

	private record EmployeeCycle(Long employeeId, Long cycleId) {
	}

	private record FeedbackTrendWindow(LocalDate startDate, LocalDate endDate) {
	}

	private static class FeedbackTrendAccumulator {
		private long feedbackCount;
		private long acknowledgedCount;
		private double ratingTotal;
		private long ratedCount;
		private final Set<Long> recipients = new java.util.HashSet<>();
		private final Set<Long> engagedRecipients = new java.util.HashSet<>();

		private void add(Feedback feedback) {
			feedbackCount++;
			recipients.add(feedback.getEmployeeId());
			if (Boolean.TRUE.equals(feedback.getAcknowledged())) {
				acknowledgedCount++;
				engagedRecipients.add(feedback.getEmployeeId());
			}
			Double rating = feedback.getRating();
			if (rating != null && Double.isFinite(rating)) {
				ratingTotal += rating;
				ratedCount++;
			}
		}

		private FeedbackTrend toTrend(YearMonth month) {
			String label = month.getMonth().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH)
					+ " " + month.getYear();
			Double averageRating = ratedCount == 0 ? null : round(ratingTotal / ratedCount);
			double acknowledgementRate = feedbackCount == 0 ? 0.0
					: round(acknowledgedCount * 100.0 / feedbackCount);
			return new FeedbackTrend(label, feedbackCount, acknowledgedCount, acknowledgementRate,
					recipients.size(), engagedRecipients.size(), averageRating, ratedCount);
		}
	}
}
