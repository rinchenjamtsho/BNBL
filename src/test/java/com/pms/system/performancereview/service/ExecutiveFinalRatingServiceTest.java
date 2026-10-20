package com.pms.system.performancereview.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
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
	private SystemConfigRepository systemConfigRepository;
	@Mock
	private EmployeeRepository employeeRepository;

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
		when(performanceReviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(PLAN_ID)).thenReturn(Optional.of(plan));
	}

	@Test
	void calculatesAndSavesWeightedExecutiveFinalRating() {
		prepareSheetsAndWeights();
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(new PerformanceCycle()));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 60, 1L), goal(102L, 40, 2L)));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(CORPORATE_SHEET_ID))
				.thenReturn(List.of(goal(103L, 25, 3L), goal(104L, 75, 4L)));
		when(ratingScaleRepository.findById(1L)).thenReturn(Optional.of(rating(2)));
		when(ratingScaleRepository.findById(2L)).thenReturn(Optional.of(rating(4)));
		when(ratingScaleRepository.findById(3L)).thenReturn(Optional.of(rating(3)));
		when(ratingScaleRepository.findById(4L)).thenReturn(Optional.of(rating(4)));

		service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID);

		assertEquals(0, new BigDecimal("2.80").compareTo(review.getIndividualGoalsheetScore()));
		assertEquals(0, new BigDecimal("3.75").compareTo(review.getCorporateScore()));
		assertEquals(0, new BigDecimal("3.18").compareTo(review.getFinalScore()));
		verify(performanceReviewRepository).save(review);
	}

	@Test
	void doesNotSaveWhenAnExecutiveScorecardIsIncomplete() {
		when(performanceCycleRepository.findById(CYCLE_ID)).thenReturn(Optional.of(new PerformanceCycle()));
		when(goalSheetRepository.findByEmployeeIdAndPerformanceCycleId(EMPLOYEE_ID, CYCLE_ID))
				.thenReturn(List.of(individualSheet, corporateSheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(INDIVIDUAL_SHEET_ID))
				.thenReturn(List.of(goal(101L, 100, null)));

		assertThrows(IllegalStateException.class, () -> service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID));

		verify(performanceReviewRepository, never()).save(review);
	}

	@Test
	void preventsCalculatingAnotherEmployeesReview() {
		plan.setEmployeeId(99L);

		assertThrows(IllegalStateException.class, () -> service.calculateAndSave(REVIEW_ID, EMPLOYEE_ID));

		verify(goalSheetRepository, never()).findByEmployeeIdAndPerformanceCycleId(EMPLOYEE_ID, CYCLE_ID);
		verify(performanceReviewRepository, never()).save(review);
	}

	private static GoalSheet sheet(Long id, String templateCode) {
		GoalSheet sheet = new GoalSheet();
		sheet.setId(id);
		sheet.setTemplateCode(templateCode);
		sheet.setActive(true);
		sheet.setStatus(ApplicationStatus.ACCEPTED);
		return sheet;
	}

	private void prepareSheetsAndWeights() {
		when(goalSheetRepository.findByEmployeeIdAndPerformanceCycleId(EMPLOYEE_ID, CYCLE_ID))
				.thenReturn(List.of(individualSheet, corporateSheet));
		when(systemConfigRepository.findByConfigKey("appraisal.executive.individual-weight-percent"))
				.thenReturn(Optional.of(config("appraisal.executive.individual-weight-percent", "60")));
		when(systemConfigRepository.findByConfigKey("appraisal.executive.corporate-weight-percent"))
				.thenReturn(Optional.of(config("appraisal.executive.corporate-weight-percent", "40")));
	}

	private static Goal goal(Long id, double weightage, Long ratingId) {
		Goal goal = new Goal();
		goal.setId(id);
		goal.setActive(true);
		goal.setWeightage(weightage);
		goal.setRatingScaleId(ratingId);
		return goal;
	}

	private static RatingScale rating(double value) {
		RatingScale rating = new RatingScale();
		rating.setRatingValue(value);
		return rating;
	}

	private static SystemConfig config(String key, String value) {
		SystemConfig config = new SystemConfig();
		config.setConfigKey(key);
		config.setConfigValue(value);
		config.setActive(true);
		return config;
	}
}
