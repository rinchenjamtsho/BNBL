package com.pms.system.performancereview.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.pms.system.feedback.service.Feedback360ReportService;
import com.pms.system.pms.entity.SystemConfig;
import com.pms.system.pms.repository.SystemConfigRepository;

class Appraisal360ScoringServiceTest {

	@Test
	void combinesBaseAndApproved360RatingsUsingConfiguredRoleAndYearWeight() {
		Feedback360ReportService feedback360ReportService = mock(Feedback360ReportService.class);
		SystemConfigRepository configRepository = mock(SystemConfigRepository.class);
		Appraisal360ScoringService service = new Appraisal360ScoringService(feedback360ReportService,
				configRepository);
		SystemConfig config = new SystemConfig();
		config.setConfigValue("20");
		config.setActive(true);
		when(configRepository.findByConfigKey("appraisal.360.chief.weight-percent.2026"))
				.thenReturn(Optional.of(config));
		when(feedback360ReportService.getApprovedRating(5L, 2026)).thenReturn(new BigDecimal("4"));

		Appraisal360ScoringService.ScoringResult result = service.includeApproved360Score(
				5L, 2026, "chief", new BigDecimal("3"));

		assertEquals(new BigDecimal("2.60"), result.combinedRating());
		assertEquals(new BigDecimal("4"), result.feedback360Rating());
		assertEquals(new BigDecimal("1.00"), result.feedback360AppraisalRating());
		assertEquals(new BigDecimal("20"), result.feedback360WeightPercent());
	}

	@Test
	void convertsTheLowestQuartileScoreToTheLowestAppraisalRating() {
		Feedback360ReportService feedback360ReportService = mock(Feedback360ReportService.class);
		SystemConfigRepository configRepository = mock(SystemConfigRepository.class);
		Appraisal360ScoringService service = new Appraisal360ScoringService(feedback360ReportService,
				configRepository);
		SystemConfig config = new SystemConfig();
		config.setConfigValue("20");
		config.setActive(true);
		when(configRepository.findByConfigKey("appraisal.360.chief.weight-percent.2026"))
				.thenReturn(Optional.of(config));
		when(feedback360ReportService.getApprovedRating(5L, 2026)).thenReturn(new BigDecimal("1"));

		Appraisal360ScoringService.ScoringResult result = service.includeApproved360Score(
				5L, 2026, "chief", new BigDecimal("3"));

		assertEquals(new BigDecimal("5.00"), result.feedback360AppraisalRating());
		assertEquals(new BigDecimal("3.40"), result.combinedRating());
	}

	@Test
	void doesNotAssume360AppliesToTheCeo() {
		assertNull(Appraisal360ScoringService.categoryForTitle("Chief Executive Officer"));
		assertNull(Appraisal360ScoringService.categoryForTitle("CEO"));
		assertEquals("director", Appraisal360ScoringService.categoryForTitle("Vertical Director"));
		assertEquals("chief", Appraisal360ScoringService.categoryForTitle("Chief Risk Officer"));
		assertEquals("branch-manager", Appraisal360ScoringService.categoryForTitle("Branch Manager"));
	}

	@Test
	void refusesToCalculateWhenAnnualRoleWeightHasNotBeenConfigured() {
		Feedback360ReportService feedback360ReportService = mock(Feedback360ReportService.class);
		SystemConfigRepository configRepository = mock(SystemConfigRepository.class);
		Appraisal360ScoringService service = new Appraisal360ScoringService(feedback360ReportService,
				configRepository);
		when(configRepository.findByConfigKey("appraisal.360.director.weight-percent.2026"))
				.thenReturn(Optional.empty());

		assertThrows(IllegalStateException.class, () -> service.includeApproved360Score(
				5L, 2026, "director", new BigDecimal("3")));
		verify(feedback360ReportService, never()).getApprovedRating(5L, 2026);
	}
}
