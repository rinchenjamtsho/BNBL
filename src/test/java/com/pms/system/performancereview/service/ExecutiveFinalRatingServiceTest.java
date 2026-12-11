package com.pms.system.performancereview.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.ReviewType;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.feedback.service.Feedback360ReportService;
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

@ExtendWith(MockitoExtension.class)
class ExecutiveFinalRatingServiceTest {

	private static final Long EMPLOYEE_ID = 2L;
	private static final Long PLAN_ID = 3L;
	private static final Long CYCLE_ID = 4L;
	private static final Long REVIEW_ID = 7L;
	private static final Long INDIVIDUAL_SHEET_ID = 10L;
	private static final Long CORPORATE_SHEET_ID = 11L;

	@Mock
	private PerformanceReviewRepository performanceReviewRepository;
	@Mock
	private PerformancePlanRepository performancePlanRepository;
	@Mock
	private PerformanceCycleRepository performanceCycleRepository;
	@Mock
	private GoalSheetRepository goalSheetRepository;
	@Mock
	private GoalRepository goalRepository;
	@Mock
	private RatingScaleRepository ratingScaleRepository;
	@Mock
	private EmployeeRepository employeeRepository;
	@Mock
	private Feedback360ReportService feedback360ReportService;
	@Mock
	private SystemConfigService systemConfigService;

	@InjectMocks
	private ExecutiveFinalRatingService service;

	private PerformanceReview review;
	private PerformancePlan plan;
	private GoalSheet individualSheet;
	private GoalSheet corporateSheet;

	@BeforeEach
	void setUp() {
		review = new PerformanceReview();
		review.setId(REVIEW_ID);
		review.setPerformancePlanId(PLAN_ID);
		review.setReviewType(ReviewType.YEAR_END);

		plan = new PerformancePlan();
		plan.setId(PLAN_ID);
		plan.setEmployeeId(EMPLOYEE_ID);
		plan.setPerformanceCycleId(CYCLE_ID);

		individualSheet = sheet(INDIVIDUAL_SHEET_ID, "Individual_Goalsheet");
		corporateSheet = sheet(CORPORATE_SHEET_ID, "CorporateScorecard_Assessment");

		when(employeeRepository.existsById(EMPLOYEE_ID)).thenReturn(true);
		when(employeeRepository.findDesignationNameByEmployeeId(EMPLOYEE_ID)).thenReturn(Optional.of("Director"));
		ExecutiveAppraisalWeightConfiguration defaults =
				new ExecutiveAppraisalWeightConfiguration(new BigDecimal("60"), new BigDecimal("40"));
		lenient().when(systemConfigService.getExecutiveAppraisalWeightConfiguration()).thenReturn(defaults);
		lenient().when(systemConfigService.getExecutiveAppraisalWeightConfiguration(2026, "Director"))
				.thenReturn(defaults);
		lenient().when(systemConfigService.getExecutiveAppraisalWeightConfiguration(
				2026, "Chief Financial Officer")).thenReturn(defaults);
		lenient().when(performanceReviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review));
		lenient().when(performancePlanRepository.findById(PLAN_ID)).thenReturn(Optional.of(plan));
	}

	@Test
	void calculatesAndSavesWeightedExecutiveFinalRating() {
		prepareSheetsAndWeights();
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 60, 1L), goal(102L, 40, 2L)));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(CORPORATE_SHEET_ID))
				.thenReturn(List.of(goal(103L, 25, 3L), goal(104L, 75, 4L)));
		when(ratingScaleRepository.findById(1L)).thenReturn(Optional.of(rating(2)));
		when(ratingScaleRepository.findById(2L)).thenReturn(Optional.of(rating(4)));
		service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID);

		assertEquals(0, new BigDecimal("2.80").compareTo(review.getIndividualGoalsheetScore()));
		assertEquals(0, new BigDecimal("3.75").compareTo(review.getCorporateScore()));
		assertEquals(0, new BigDecimal("60.000000").compareTo(review.getIndividualWeightPercent()));
		assertEquals(0, new BigDecimal("40.000000").compareTo(review.getCorporateWeightPercent()));
		assertEquals(0, new BigDecimal("3.18").compareTo(review.getFinalScore()));
		assertNull(review.getFeedback360Score());
		assertNull(review.getFeedback360WeightPercent());
		verify(goalSheetRepository).findByPerformanceCycleIdAndTemplateCodeAndActiveTrueOrderByCreatedAtDesc(
				CYCLE_ID, "CorporateScorecard_Assessment");
		verify(performanceReviewRepository).save(review);
	}

	@Test
	void executiveAppraisalUsesTheScoreRecordedAtBoardApproval() {
		prepareSheetsAndWeights();
		corporateSheet.setCorporateResultsScore(new BigDecimal("4.25"));
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 100, 1L)));
		when(ratingScaleRepository.findById(1L)).thenReturn(Optional.of(rating(3)));
		service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID);

		assertEquals(new BigDecimal("4.25"), review.getCorporateScore());
		assertEquals(0, new BigDecimal("3.50").compareTo(review.getFinalScore()));
		verify(goalRepository, never()).findByGoalSheetIdOrderByGoalTitleAsc(CORPORATE_SHEET_ID);
	}

	@Test
	void showsBoardApprovedCorporateScoreForChiefWithApprovedSheetStatus() {
		when(employeeRepository.findDesignationNameByEmployeeId(EMPLOYEE_ID))
				.thenReturn(Optional.of("Chief Financial Officer"));
		prepareSheetsAndWeights();
		corporateSheet.setStatus(ApplicationStatus.APPROVED);
		corporateSheet.setCorporateResultsScore(new BigDecimal("4.25"));
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
		when(performancePlanRepository.findByEmployeeIdOrderByCreatedAtDesc(EMPLOYEE_ID))
				.thenReturn(List.of(plan));
		when(performanceReviewRepository.findByPerformancePlanIdAndReviewType(PLAN_ID, ReviewType.YEAR_END))
				.thenReturn(Optional.of(review));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 100, 1L)));
		when(ratingScaleRepository.findById(1L)).thenReturn(Optional.of(rating(3)));

		ExecutiveFinalRatingDTO row = service.getFinalRatings(EMPLOYEE_ID).get(0);

		assertEquals(new BigDecimal("4.25"), row.corporateScore());
		assertEquals(0, new BigDecimal("3.50").compareTo(row.finalScore()));
		assertTrue(row.readyToFinalize());
	}

	@Test
	void listsBoardApprovedCorporateScorecardWhenNoIndividualPlanExists() {
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setId(CYCLE_ID);
		cycle.setPerformanceYear(2026);
		cycle.setCycleName("Annual");
		corporateSheet.setCorporateResultsScore(new BigDecimal("4.25"));
		when(performanceCycleRepository.findAllByOrderByPerformanceYearDescStartDateDesc())
				.thenReturn(List.of(cycle));
		when(goalSheetRepository.findByPerformanceCycleIdAndTemplateCodeAndActiveTrueOrderByCreatedAtDesc(
				CYCLE_ID, "CorporateScorecard_Assessment")).thenReturn(List.of(corporateSheet));

		List<ExecutiveFinalRatingDTO> rows = service.getFinalRatings(EMPLOYEE_ID);

		assertEquals(1, rows.size());
		assertEquals(new BigDecimal("4.25"), rows.get(0).corporateScore());
		assertNull(rows.get(0).individualGoalsheetScore());
		assertFalse(rows.get(0).readyToFinalize());
	}

	@Test
	void usesBoardApprovedScorecardResultsInsteadOfAnUnapprovedActiveScorecard() {
		prepareSheetsAndWeights();
		GoalSheet unapprovedScorecard = sheet(12L, "CorporateScorecard_Assessment");
		unapprovedScorecard.setCorporateResultsApprovedAt(null);
		unapprovedScorecard.setCorporateResultsScore(null);
		corporateSheet.setCorporateResultsScore(new BigDecimal("4.25"));
		when(goalSheetRepository.findByPerformanceCycleIdAndTemplateCodeAndActiveTrueOrderByCreatedAtDesc(
				CYCLE_ID, "CorporateScorecard_Assessment"))
						.thenReturn(List.of(unapprovedScorecard, corporateSheet));
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 100, 1L)));
		when(ratingScaleRepository.findById(1L)).thenReturn(Optional.of(rating(3)));
		when(performancePlanRepository.findByEmployeeIdOrderByCreatedAtDesc(EMPLOYEE_ID))
				.thenReturn(List.of(plan));
		when(performanceReviewRepository.findByPerformancePlanIdAndReviewType(PLAN_ID, ReviewType.YEAR_END))
				.thenReturn(Optional.of(review));

		ExecutiveFinalRatingDTO row = service.getFinalRatings(EMPLOYEE_ID).get(0);

		assertEquals(new BigDecimal("4.25"), row.corporateScore());
		assertEquals(0, new BigDecimal("3.50").compareTo(row.finalScore()));
		assertTrue(row.readyToFinalize());
	}

	@Test
	void requiresBoardApprovalBeforeUsingCorporateResultsInExecutiveAppraisal() {
		prepareSheetsAndWeights();
		corporateSheet.setCorporateResultsApprovedAt(null);
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 100, 1L)));
		when(ratingScaleRepository.findById(1L)).thenReturn(Optional.of(rating(3)));

		IllegalStateException exception = assertThrows(IllegalStateException.class,
				() -> service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID));

		assertTrue(exception.getMessage().contains("approved by the Board"));
		verify(performanceReviewRepository, never()).save(review);
		verify(goalRepository, never()).findByGoalSheetIdOrderByGoalTitleAsc(CORPORATE_SHEET_ID);
	}

	@Test
	void savedExecutiveBreakdownDoesNotBypassCorporateBoardApproval() {
		corporateSheet.setCorporateResultsApprovedAt(null);
		review.setIndividualGoalsheetScore(new BigDecimal("2.80"));
		review.setCorporateScore(new BigDecimal("3.75"));
		review.setIndividualWeightPercent(new BigDecimal("60"));
		review.setCorporateWeightPercent(new BigDecimal("40"));
		review.setFinalScore(new BigDecimal("3.18"));
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
		when(performancePlanRepository.findByEmployeeIdOrderByCreatedAtDesc(EMPLOYEE_ID))
				.thenReturn(List.of(plan));
		when(performanceReviewRepository.findByPerformancePlanIdAndReviewType(PLAN_ID, ReviewType.YEAR_END))
				.thenReturn(Optional.of(review));
		when(goalSheetRepository.findByPerformanceCycleIdAndTemplateCodeAndActiveTrueOrderByCreatedAtDesc(
				CYCLE_ID, "CorporateScorecard_Assessment")).thenReturn(List.of(corporateSheet));

		ExecutiveFinalRatingDTO row = service.getFinalRatings(EMPLOYEE_ID).get(0);

		assertNull(row.corporateScore());
		assertFalse(row.readyToFinalize());
		assertTrue(row.statusMessage().contains("approved by the Board"));
	}

	@Test
	void showsUnreleasedExecutiveScoresWithoutBlending360Feedback() {
		prepareSheetsAndWeights();
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
		when(performancePlanRepository.findByEmployeeIdOrderByCreatedAtDesc(EMPLOYEE_ID))
				.thenReturn(List.of(plan));
		when(performanceReviewRepository.findByPerformancePlanIdAndReviewType(PLAN_ID, ReviewType.YEAR_END))
				.thenReturn(Optional.of(review));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 60, 1L), goal(102L, 40, 2L)));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(CORPORATE_SHEET_ID))
				.thenReturn(List.of(goal(103L, 25, 3L), goal(104L, 75, 4L)));
		when(ratingScaleRepository.findById(1L)).thenReturn(Optional.of(rating(2)));
		when(ratingScaleRepository.findById(2L)).thenReturn(Optional.of(rating(4)));
		ExecutiveFinalRatingDTO row = service.getFinalRatings(EMPLOYEE_ID).get(0);

		assertEquals(0, new BigDecimal("2.80").compareTo(row.individualGoalsheetScore()));
		assertEquals(0, new BigDecimal("3.75").compareTo(row.corporateScore()));
		assertEquals(0, new BigDecimal("60.000000").compareTo(row.individualWeightPercent()));
		assertEquals(0, new BigDecimal("40.000000").compareTo(row.corporateWeightPercent()));
		assertEquals(0, new BigDecimal("1.68").compareTo(row.individualWeightedScore()));
		assertEquals(0, new BigDecimal("1.5").compareTo(row.corporateWeightedScore()));
		assertEquals(0, new BigDecimal("3.18").compareTo(row.finalScore()));
		assertTrue(row.readyToFinalize());
		assertFalse(row.finalRatingReleased());
	}

	@Test
	void loadsApproved360SummarySeparatelyFromTheGoalSheetFinalRating() {
		Feedback360FinalReportDTO report = new Feedback360FinalReportDTO("Annual 2026", 2026, "Employee",
				"CEO", "Executive Office", "SR2026-01", true, new BigDecimal("3.00"),
				"Approved aggregate score.", List.of(), List.of(), List.of(), List.of(), "", "");
		when(feedback360ReportService.getApprovedFinalReportsForEmployee(EMPLOYEE_ID))
				.thenReturn(List.of(report));

		List<Feedback360FinalReportDTO> reports = service.getFinal360Ratings(EMPLOYEE_ID);

		assertEquals(List.of(report), reports);
		verify(feedback360ReportService).getApprovedFinalReportsForEmployee(EMPLOYEE_ID);
	}

	@Test
	void listsAndCalculatesGoalSheetsWithoutAYearEndReviewRecord() {
		prepareSheetsAndWeights();
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setId(CYCLE_ID);
		cycle.setPerformanceYear(2026);
		cycle.setCycleName("Annual 2026");
		when(performanceCycleRepository.findAllByOrderByPerformanceYearDescStartDateDesc())
				.thenReturn(List.of(cycle));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 60, 1L), goal(102L, 40, 2L)));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(CORPORATE_SHEET_ID))
				.thenReturn(List.of(goal(103L, 25, 3L), goal(104L, 75, 4L)));
		when(ratingScaleRepository.findById(1L)).thenReturn(Optional.of(rating(2)));
		when(ratingScaleRepository.findById(2L)).thenReturn(Optional.of(rating(4)));

		ExecutiveFinalRatingDTO row = service.getFinalRatings(EMPLOYEE_ID).get(0);

		assertNull(row.performanceReviewId());
		assertEquals("Annual 2026", row.performanceCycleName());
		assertEquals(0, new BigDecimal("2.80").compareTo(row.individualGoalsheetScore()));
		assertEquals(0, new BigDecimal("3.75").compareTo(row.corporateScore()));
		assertEquals(0, new BigDecimal("3.18").compareTo(row.finalScore()));
		assertTrue(row.readyToFinalize());
		assertTrue(row.statusMessage().contains("no year-end review record"));
	}

	@Test
	void alwaysAppliesSixtyFortyWeightsToExecutiveGoalSheets() {
		prepareSheetsAndWeights();
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 60, 1L), goal(102L, 40, 2L)));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(CORPORATE_SHEET_ID))
				.thenReturn(List.of(goal(103L, 25, 3L), goal(104L, 75, 4L)));
		when(ratingScaleRepository.findById(1L)).thenReturn(Optional.of(rating(2)));
		when(ratingScaleRepository.findById(2L)).thenReturn(Optional.of(rating(4)));
		service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID);

		assertEquals(0, new BigDecimal("2.80").compareTo(review.getIndividualGoalsheetScore()));
		assertEquals(0, new BigDecimal("3.75").compareTo(review.getCorporateScore()));
		assertEquals(0, new BigDecimal("60.000000").compareTo(review.getIndividualWeightPercent()));
		assertEquals(0, new BigDecimal("40.000000").compareTo(review.getCorporateWeightPercent()));
		assertEquals(0, new BigDecimal("3.18").compareTo(review.getFinalScore()));
		verify(performanceReviewRepository).save(review);
	}

	@Test
	void calculatesFinalRatingUsingConfiguredExecutiveWeights() {
		prepareSheetsAndWeights();
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
		when(systemConfigService.getExecutiveAppraisalWeightConfiguration(2026, "Director"))
				.thenReturn(new ExecutiveAppraisalWeightConfiguration(
						new BigDecimal("70"), new BigDecimal("30")));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 60, 1L), goal(102L, 40, 2L)));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(CORPORATE_SHEET_ID))
				.thenReturn(List.of(goal(103L, 25, 3L), goal(104L, 75, 4L)));
		when(ratingScaleRepository.findById(1L)).thenReturn(Optional.of(rating(2)));
		when(ratingScaleRepository.findById(2L)).thenReturn(Optional.of(rating(4)));

		service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID);

		assertEquals(0, new BigDecimal("70.000000").compareTo(review.getIndividualWeightPercent()));
		assertEquals(0, new BigDecimal("30.000000").compareTo(review.getCorporateWeightPercent()));
		assertEquals(0, new BigDecimal("3.09").compareTo(review.getFinalScore()));
	}

	@Test
	void recalculatesReleasedRatingFromGoalSheetsUsingSixtyFortyWeights() {
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setId(CYCLE_ID);
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
		when(performancePlanRepository.findByEmployeeIdOrderByCreatedAtDesc(EMPLOYEE_ID))
				.thenReturn(List.of(plan));
		when(performanceReviewRepository.findByPerformancePlanIdAndReviewType(PLAN_ID, ReviewType.YEAR_END))
				.thenReturn(Optional.of(review));
		when(goalSheetRepository.findByEmployeeIdAndPerformanceCycleId(EMPLOYEE_ID, CYCLE_ID))
				.thenReturn(List.of(individualSheet));
		when(goalSheetRepository.findByPerformanceCycleIdAndTemplateCodeAndActiveTrueOrderByCreatedAtDesc(
				CYCLE_ID, "CorporateScorecard_Assessment")).thenReturn(List.of(corporateSheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 60, 1L), goal(102L, 40, 2L)));
		when(ratingScaleRepository.findById(1L)).thenReturn(Optional.of(rating(2)));
		when(ratingScaleRepository.findById(2L)).thenReturn(Optional.of(rating(4)));
		corporateSheet.setCorporateResultsScore(new BigDecimal("3.75"));
		review.setFinalScore(new BigDecimal("2.82"));
		review.setIndividualGoalsheetScore(new BigDecimal("2.80"));
		review.setCorporateScore(new BigDecimal("3.75"));
		review.setIndividualWeightPercent(new BigDecimal("40.000000"));
		review.setCorporateWeightPercent(new BigDecimal("40.000000"));
		review.setFeedback360WeightPercent(new BigDecimal("20.00"));
		review.setFeedback360Score(new BigDecimal("4.00"));
		review.setConvergedRating(new BigDecimal("3"));
		review.setFinalRatingReleasedAt(LocalDateTime.of(2026, 11, 19, 0, 0));

		ExecutiveFinalRatingDTO row = service.getFinalRatings(EMPLOYEE_ID).get(0);

		assertEquals(0, new BigDecimal("2.80").compareTo(row.individualGoalsheetScore()));
		assertEquals(0, new BigDecimal("3.75").compareTo(row.corporateScore()));
		assertEquals(0, new BigDecimal("60").compareTo(row.individualWeightPercent()));
		assertEquals(0, new BigDecimal("40").compareTo(row.corporateWeightPercent()));
		assertEquals(0, new BigDecimal("1.68").compareTo(row.individualWeightedScore()));
		assertEquals(0, new BigDecimal("1.50").compareTo(row.corporateWeightedScore()));
		assertEquals(0, new BigDecimal("3.18").compareTo(row.finalScore()));
	}

	@Test
	void doesNotSaveAndReportsAllIncompleteExecutiveScorecards() {
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(new PerformanceCycle()));
		when(goalSheetRepository.findByEmployeeIdAndPerformanceCycleId(EMPLOYEE_ID, CYCLE_ID))
				.thenReturn(List.of(individualSheet));
		when(goalSheetRepository.findByPerformanceCycleIdAndTemplateCodeAndActiveTrueOrderByCreatedAtDesc(
				CYCLE_ID, "CorporateScorecard_Assessment")).thenReturn(List.of(corporateSheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 50, null), goal(102L, 50, null)));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(CORPORATE_SHEET_ID))
				.thenReturn(List.of(goal(201L, 50, null), goal(202L, 50, null)));

		IllegalStateException exception = assertThrows(
				IllegalStateException.class, () -> service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID));

		assertTrue(exception.getMessage().contains("Goal 101 has no rating."));
		assertTrue(exception.getMessage().contains("Goal 102 has no rating."));
		assertTrue(exception.getMessage().contains("Goal 201 has no valid manual score"));
		assertTrue(exception.getMessage().contains("Goal 202 has no valid manual score"));
		verify(performanceReviewRepository, never()).save(review);
	}

	@Test
	void reportsMissingRatingsEvenWhenTheirGoalWeightsAreInvalid() {
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(new PerformanceCycle()));
		when(goalSheetRepository.findByEmployeeIdAndPerformanceCycleId(EMPLOYEE_ID, CYCLE_ID))
				.thenReturn(List.of(individualSheet));
		when(goalSheetRepository.findByPerformanceCycleIdAndTemplateCodeAndActiveTrueOrderByCreatedAtDesc(
				CYCLE_ID, "CorporateScorecard_Assessment")).thenReturn(List.of(corporateSheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, -10, null), goal(102L, 120, 1L)));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(CORPORATE_SHEET_ID))
				.thenReturn(List.of(goal(201L, 100, null)));

		IllegalStateException exception = assertThrows(
				IllegalStateException.class, () -> service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID));

		assertTrue(exception.getMessage().contains("Goal 101 has an invalid goal weight."));
		assertTrue(exception.getMessage().contains("Goal 101 has no rating."));
		assertTrue(exception.getMessage().contains("Goal 102 has an invalid goal weight."));
		assertTrue(exception.getMessage().contains("Goal 201 has no valid manual score"));
		assertTrue(exception.getMessage().contains("Individual goalsheet goal weights must total 100 percent."));
		verify(performanceReviewRepository, never()).save(review);
	}

	@Test
	void doesNotSaveWhenAnExecutiveScoreUsesAnInactiveRatingScale() {
		prepareSheetsAndWeights();
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 100, 1L)));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(CORPORATE_SHEET_ID))
				.thenReturn(List.of(goal(103L, 100, 2L)));
		RatingScale inactiveRating = rating(3);
		inactiveRating.setActive(false);
		when(ratingScaleRepository.findById(1L)).thenReturn(Optional.of(inactiveRating));

		assertThrows(IllegalStateException.class, () -> service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID));

		verify(performanceReviewRepository, never()).save(review);
	}

	@Test
	void reportsNonFiniteExecutiveRatingsAsInvalidInputs() {
		prepareSheetsAndWeights();
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 100, 1L)));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(CORPORATE_SHEET_ID))
				.thenReturn(List.of(goal(103L, 100, 2L)));
		when(ratingScaleRepository.findById(1L)).thenReturn(Optional.of(rating(Double.NaN)));

		IllegalStateException exception = assertThrows(
				IllegalStateException.class, () -> service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID));

		assertTrue(exception.getMessage().contains("Goal 101 has a missing or invalid rating."));
		verify(performanceReviewRepository, never()).save(review);
	}

	@Test
	void rejectsCorporateManualScoresOutsideTheOneToFiveScale() {
		prepareSheetsAndWeights();
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 100, 1L)));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(CORPORATE_SHEET_ID))
				.thenReturn(List.of(goal(103L, 100, 6L)));
		when(ratingScaleRepository.findById(1L)).thenReturn(Optional.of(rating(3)));

		IllegalStateException exception = assertThrows(
				IllegalStateException.class, () -> service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID));

		assertTrue(exception.getMessage().contains("Goal 103 has no valid manual score from 1 to 5."));
		verify(performanceReviewRepository, never()).save(review);
	}

	@Test
	void preventsCalculatingAnotherEmployeesReview() {
		plan.setEmployeeId(99L);

		assertThrows(IllegalStateException.class, () -> service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID));

		verify(goalSheetRepository, never()).findByEmployeeIdAndPerformanceCycleId(EMPLOYEE_ID, CYCLE_ID);
		verify(performanceReviewRepository, never()).save(review);
	}

	@Test
	void preventsRecalculatingAfterEmployeeSignOff() {
		review.setEmployeeSignedOffAt(LocalDateTime.of(2026, 11, 19, 0, 0));

		IllegalStateException exception = assertThrows(
				IllegalStateException.class, () -> service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID));

		assertEquals(
				"Recalculation is locked after supervisor rating submission, sign-off, or convergence.",
				exception.getMessage());
		verify(goalSheetRepository, never()).findByEmployeeIdAndPerformanceCycleId(EMPLOYEE_ID, CYCLE_ID);
		verify(performanceReviewRepository, never()).save(review);
	}

	@Test
	void preventsRecalculatingAfterSupervisorRatingSubmission() {
		review.setManagerRating(new BigDecimal("3.00"));

		IllegalStateException exception = assertThrows(
				IllegalStateException.class, () -> service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID));

		assertEquals(
				"Recalculation is locked after supervisor rating submission, sign-off, or convergence.",
				exception.getMessage());
		verify(goalSheetRepository, never()).findByEmployeeIdAndPerformanceCycleId(EMPLOYEE_ID, CYCLE_ID);
		verify(performanceReviewRepository, never()).save(review);
	}

	@Test
	void marksSignedOffRatingsAsLockedInTheExecutiveView() {
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setPerformanceYear(2026);
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(cycle));
		when(performancePlanRepository.findByEmployeeIdOrderByCreatedAtDesc(EMPLOYEE_ID))
				.thenReturn(List.of(plan));
		when(performanceReviewRepository.findByPerformancePlanIdAndReviewType(PLAN_ID, ReviewType.YEAR_END))
				.thenReturn(Optional.of(review));
		review.setFinalScore(new BigDecimal("2.82"));
		review.setIndividualGoalsheetScore(new BigDecimal("2.80"));
		review.setCorporateScore(new BigDecimal("3.75"));
		review.setIndividualWeightPercent(new BigDecimal("60"));
		review.setCorporateWeightPercent(new BigDecimal("40"));
		review.setFeedback360Score(new BigDecimal("4"));
		review.setFeedback360WeightPercent(new BigDecimal("20"));
		review.setManagerRating(new BigDecimal("3.00"));
		review.setEmployeeSignedOffAt(LocalDateTime.of(2026, 11, 19, 0, 0));

		ExecutiveFinalRatingDTO row = service.getFinalRatings(EMPLOYEE_ID).get(0);

		assertFalse(row.readyToFinalize());
		assertEquals(
				"Recalculation is locked after supervisor rating submission, sign-off, or convergence.",
				row.statusMessage());
		assertNull(row.finalScore());
	}

	private static GoalSheet sheet(Long id, String templateCode) {
		GoalSheet sheet = new GoalSheet();
		sheet.setId(id);
		sheet.setTemplateCode(templateCode);
		sheet.setActive(true);
		sheet.setStatus(ApplicationStatus.ACCEPTED);
		if ("CorporateScorecard_Assessment".equals(templateCode)) {
			sheet.setCorporateResultsApprovedAt(java.time.LocalDateTime.now());
		}
		return sheet;
	}

	private void prepareSheetsAndWeights() {
		when(goalSheetRepository.findByEmployeeIdAndPerformanceCycleId(EMPLOYEE_ID, CYCLE_ID))
				.thenReturn(List.of(individualSheet));
		lenient().when(goalSheetRepository.findByPerformanceCycleIdAndTemplateCodeAndActiveTrueOrderByCreatedAtDesc(
				CYCLE_ID, "CorporateScorecard_Assessment")).thenReturn(List.of(corporateSheet));
	}

	private static Goal goal(Long id, double weightage, Long ratingId) {
		Goal goal = new Goal();
		goal.setId(id);
		goal.setActive(true);
		goal.setWeightage(weightage);
		goal.setRatingScaleId(ratingId);
		if (ratingId != null) {
			goal.setManualScore(BigDecimal.valueOf(ratingId));
		}
		return goal;
	}

	private static RatingScale rating(double value) {
		RatingScale rating = new RatingScale();
		rating.setRatingValue(value);
		return rating;
	}

}
