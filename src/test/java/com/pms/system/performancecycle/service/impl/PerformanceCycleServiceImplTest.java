package com.pms.system.performancecycle.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.enums.AppraisalCycleType;
import com.pms.system.performancecycle.service.impl.PerformanceCycleServiceImpl;
import com.pms.system.pms.dto.PerformanceCycleAppraisalPeriodDTO;
import com.pms.system.pms.dto.PerformanceCycleDTO;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.mapper.PerformanceCycleMapper;
import com.pms.system.pms.repository.PerformanceCycleRepository;

@ExtendWith(MockitoExtension.class)
class PerformanceCycleServiceImplTest {

	@Mock
	private PerformanceCycleRepository performanceCycleRepository;

	@Mock
	private PerformanceCycleMapper performanceCycleMapper;

	@InjectMocks
	private PerformanceCycleServiceImpl service;

	@Test
	void createsQuarterlyCycleWithOnePersistedAppraisalPeriod() {
		PerformanceCycleDTO dto = cycleWithPeriods(AppraisalCycleType.QUARTERLY,
				period("2026-01-01", "2026-01-10"));
		when(performanceCycleRepository.existsByCycleCode("QTR-2026")).thenReturn(false);
		when(performanceCycleMapper.toEntity(dto)).thenReturn(new PerformanceCycle());
		when(performanceCycleRepository.save(any(PerformanceCycle.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
		when(performanceCycleMapper.toDTO(any(PerformanceCycle.class))).thenReturn(new PerformanceCycleDTO());

		service.createPerformanceCycle(dto);

		ArgumentCaptor<PerformanceCycle> savedCycle = ArgumentCaptor.forClass(PerformanceCycle.class);
		verify(performanceCycleRepository).save(savedCycle.capture());
		assertEquals(1, savedCycle.getValue().getAppraisalPeriods().size());
		assertEquals("2026-01-01", savedCycle.getValue().getAppraisalStartDate().toString());
		assertEquals("2026-01-10", savedCycle.getValue().getAppraisalEndDate().toString());
	}

	@Test
	void rejectsQuarterlyCycleWithoutAnAppraisalPeriod() {
		PerformanceCycleDTO dto = cycleWithPeriods(AppraisalCycleType.QUARTERLY);
		when(performanceCycleRepository.existsByCycleCode("QTR-2026")).thenReturn(false);

		assertThrows(IllegalArgumentException.class, () -> service.createPerformanceCycle(dto));
	}

	@Test
	void rejectsMoreThanOneAppraisalPeriod() {
		PerformanceCycleDTO dto = cycleWithPeriods(AppraisalCycleType.QUARTERLY,
				period("2026-01-01", "2026-01-10"),
				period("2026-04-01", "2026-04-10"));
		when(performanceCycleRepository.existsByCycleCode("QTR-2026")).thenReturn(false);

		assertThrows(IllegalArgumentException.class, () -> service.createPerformanceCycle(dto));
	}

	@Test
	void allowsAppraisalPeriodInAYearAfterThePerformanceCycle() {
		PerformanceCycleDTO dto = cycleWithPeriods(AppraisalCycleType.ANNUAL,
				period("2028-01-15", "2028-01-20"));
		when(performanceCycleRepository.existsByCycleCode("QTR-2026")).thenReturn(false);
		when(performanceCycleMapper.toEntity(dto)).thenReturn(new PerformanceCycle());
		when(performanceCycleRepository.save(any(PerformanceCycle.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
		when(performanceCycleMapper.toDTO(any(PerformanceCycle.class))).thenReturn(new PerformanceCycleDTO());

		service.createPerformanceCycle(dto);

		ArgumentCaptor<PerformanceCycle> savedCycle = ArgumentCaptor.forClass(PerformanceCycle.class);
		verify(performanceCycleRepository).save(savedCycle.capture());
		assertEquals("2028-01-15", savedCycle.getValue().getAppraisalStartDate().toString());
		assertEquals("2028-01-20", savedCycle.getValue().getAppraisalEndDate().toString());
	}

	@Test
	void rejectsAppraisalPeriodBeforePerformanceCycleStarts() {
		PerformanceCycleDTO dto = cycleWithPeriods(AppraisalCycleType.ANNUAL,
				period("2025-12-31", "2026-01-10"));
		when(performanceCycleRepository.existsByCycleCode("QTR-2026")).thenReturn(false);

		assertThrows(IllegalArgumentException.class, () -> service.createPerformanceCycle(dto));
	}

	private PerformanceCycleDTO cycleWithPeriods(AppraisalCycleType type,
			PerformanceCycleAppraisalPeriodDTO... periods) {
		PerformanceCycleDTO dto = new PerformanceCycleDTO();
		dto.setCycleCode("QTR-2026");
		dto.setCycleName("Test Cycle");
		dto.setCycleType(type);
		dto.setPerformanceYear(2026);
		dto.setStartDate("2026-01-01");
		dto.setEndDate("2026-12-31");
		dto.setAppraisalPeriods(new ArrayList<>(List.of(periods)));
		return dto;
	}

	private PerformanceCycleAppraisalPeriodDTO period(String startDate, String endDate) {
		PerformanceCycleAppraisalPeriodDTO period = new PerformanceCycleAppraisalPeriodDTO();
		period.setStartDate(startDate);
		period.setEndDate(endDate);
		return period;
	}
}
