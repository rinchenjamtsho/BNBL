package com.pms.system.performancecycle.service.impl;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.enums.PerformanceCycleStatus;
import com.pms.system.enums.AppraisalCycleType;
import com.pms.system.goalsheet.GoalRatingWindowPolicy;
import com.pms.system.performancecycle.service.PerformanceCycleService;
import com.pms.system.pms.dto.PerformanceCycleAppraisalPeriodDTO;
import com.pms.system.pms.dto.PerformanceCycleDTO;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformanceCycleAppraisalPeriod;
import com.pms.system.pms.mapper.PerformanceCycleMapper;
import com.pms.system.pms.repository.PerformanceCycleRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceCycleServiceImpl implements PerformanceCycleService {

	private final PerformanceCycleRepository performanceCycleRepository;

	private final PerformanceCycleMapper performanceCycleMapper;

	private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

	@Override
	public PerformanceCycleDTO createPerformanceCycle(PerformanceCycleDTO dto) {

		log.info("Creating performance cycle: {}", dto.getCycleCode());

		if (performanceCycleRepository.existsByCycleCode(dto.getCycleCode())) {

			throw new RuntimeException("Performance cycle code already exists: " + dto.getCycleCode());
		}

		if (dto.getCycleType() == null) {
			dto.setCycleType(AppraisalCycleType.ANNUAL);
		}
		List<PerformanceCycleAppraisalPeriodDTO> appraisalPeriods = resolveAppraisalPeriods(dto, null);
		validateDates(dto, dto.getCycleType(), appraisalPeriods);

		PerformanceCycle cycle = performanceCycleMapper.toEntity(dto);
		setAppraisalPeriods(cycle, appraisalPeriods);

		if (cycle.getActive() == null) {
			cycle.setActive(true);
		}

		if (cycle.getStatus() == null) {
			cycle.setStatus(PerformanceCycleStatus.DRAFT);
		}

		PerformanceCycle savedCycle = performanceCycleRepository.save(cycle);

		log.info("Performance cycle created successfully. ID: {}", savedCycle.getId());

		return toDTO(savedCycle);
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceCycleDTO> getAllPerformanceCycles() {
		return performanceCycleRepository.findAll().stream().map(this::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceCycleDTO> getActivePerformanceCycles() {
		return performanceCycleRepository.findByActiveTrueOrderByPerformanceYearDescStartDateDesc().stream()
				.map(this::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public PerformanceCycleDTO getPerformanceCycleById(Long id) {
		PerformanceCycle cycle = performanceCycleRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance cycle not found with ID: " + id));
		return toDTO(cycle);
	}

	@Override
	@Transactional(readOnly = true)
	public PerformanceCycleDTO getPerformanceCycleByCode(String cycleCode) {
		PerformanceCycle cycle = performanceCycleRepository.findByCycleCode(cycleCode)
				.orElseThrow(() -> new RuntimeException("Performance cycle not found with code: " + cycleCode));
		return toDTO(cycle);
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceCycleDTO> getByPerformanceYear(Integer performanceYear) {
		return performanceCycleRepository.findByPerformanceYearOrderByStartDateDesc(performanceYear).stream()
				.map(this::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public PerformanceCycleDTO getByStatus(PerformanceCycleStatus status) {
		PerformanceCycle cycle = performanceCycleRepository.findByStatus(status)
				.orElseThrow(() -> new RuntimeException("Performance cycle not found with status: " + status));
		return toDTO(cycle);
	}

	@Override
	public PerformanceCycleDTO updatePerformanceCycle(Long id, PerformanceCycleDTO dto) {

		log.info("Updating performance cycle ID: {}", id);

		PerformanceCycle cycle = performanceCycleRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance cycle not found with ID: " + id));

		if (dto.getCycleCode() != null && !dto.getCycleCode().equalsIgnoreCase(cycle.getCycleCode())) {

			if (performanceCycleRepository.existsByCycleCode(dto.getCycleCode())) {

				throw new RuntimeException("Performance cycle code already exists: " + dto.getCycleCode());
			}
		}

		AppraisalCycleType cycleType = dto.getCycleType() == null
				? (cycle.getCycleType() == null ? AppraisalCycleType.ANNUAL : cycle.getCycleType())
				: dto.getCycleType();
		List<PerformanceCycleAppraisalPeriodDTO> appraisalPeriods = resolveAppraisalPeriods(dto, cycle);
		validateDates(dto, cycleType, appraisalPeriods);

		performanceCycleMapper.updateEntity(dto, cycle);
		cycle.setCycleType(cycleType);
		setAppraisalPeriods(cycle, appraisalPeriods);

		PerformanceCycle updatedCycle = performanceCycleRepository.save(cycle);

		log.info("Performance cycle updated successfully. ID: {}", updatedCycle.getId());

		return toDTO(updatedCycle);
	}

	@Override
	public void updateStatus(Long id, PerformanceCycleStatus status) {
		log.info("Updating performance cycle status ID: {} to {}", id, status);

		PerformanceCycle cycle = performanceCycleRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance cycle not found with ID: " + id));

		cycle.setStatus(status);
		performanceCycleRepository.save(cycle);

		log.info("Performance cycle status updated successfully. ID: {}", id);
	}

	@Override
	public void deactivatePerformanceCycle(Long id) {
		PerformanceCycle cycle = performanceCycleRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance cycle not found with ID: " + id));
		cycle.setActive(false);
		performanceCycleRepository.save(cycle);
		log.info("Performance cycle deactivated successfully. ID: {}", id);
	}

	@Override
	public void activatePerformanceCycle(Long id) {
		PerformanceCycle cycle = performanceCycleRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance cycle not found with ID: " + id));
		cycle.setActive(true);
		performanceCycleRepository.save(cycle);
		log.info("Performance cycle activated successfully. ID: {}", id);
	}

	// helper class
	private void validateDates(PerformanceCycleDTO dto, AppraisalCycleType cycleType,
			List<PerformanceCycleAppraisalPeriodDTO> appraisalPeriods) {

		LocalDate startDate = parseDate(dto.getStartDate());
		LocalDate endDate = parseDate(dto.getEndDate());
		if (startDate == null || endDate == null) {
			throw new IllegalArgumentException("Performance cycle start and end dates are required.");
		}
		if (startDate.isAfter(endDate)) {
			throw new IllegalArgumentException("Performance cycle start date cannot be after end date.");
		}

		LocalDate planningStart = validatePeriod("Goal Planning", dto.getPlanningStartDate(),
				dto.getPlanningEndDate(), startDate, endDate);
		LocalDate planningEnd = parseDate(dto.getPlanningEndDate());
		LocalDate midYearStart = validatePeriod("Mid-Year Review", dto.getMidYearStartDate(),
				dto.getMidYearEndDate(), startDate, endDate);
		LocalDate midYearEnd = parseDate(dto.getMidYearEndDate());
		LocalDate firstAppraisalStart = validateAppraisalPeriods(cycleType, appraisalPeriods, startDate);
		if (planningStart != null && midYearStart != null && planningStart.isAfter(midYearStart)) {
			throw new IllegalArgumentException("Goal planning must begin before the mid-year review.");
		}
		if (planningEnd != null && midYearStart != null && planningEnd.isAfter(midYearStart)) {
			throw new IllegalArgumentException("Goal planning must end before the mid-year review begins.");
		}
		if (cycleType == AppraisalCycleType.ANNUAL && midYearEnd != null && firstAppraisalStart != null
				&& midYearEnd.isAfter(firstAppraisalStart)) {
			throw new IllegalArgumentException("The mid-year review must end before the appraisal begins.");
		}
		if (midYearEnd == null && planningEnd != null && firstAppraisalStart != null
				&& planningEnd.isAfter(firstAppraisalStart)) {
			throw new IllegalArgumentException("Goal planning must end before the appraisal begins.");
		}
	}

	private LocalDate validateAppraisalPeriods(AppraisalCycleType cycleType,
			List<PerformanceCycleAppraisalPeriodDTO> periods, LocalDate cycleStart) {
		int expectedCount = GoalRatingWindowPolicy.expectedPeriodCount(cycleType);
		List<LocalDate> parsedStarts = new ArrayList<>();
		for (PerformanceCycleAppraisalPeriodDTO period : periods) {
			if (period == null) {
				continue;
			}
			boolean hasStart = period.getStartDate() != null && !period.getStartDate().isBlank();
			boolean hasEnd = period.getEndDate() != null && !period.getEndDate().isBlank();
			if (!hasStart && !hasEnd) {
				continue;
			}
			if (hasStart != hasEnd) {
				throw new IllegalArgumentException("Every appraisal period requires both start and end dates.");
			}
			LocalDate periodStart = validateAppraisalPeriod(period, cycleStart);
			parsedStarts.add(periodStart);
		}
		if (parsedStarts.size() != expectedCount) {
			if (cycleType == AppraisalCycleType.MONTHLY && !parsedStarts.isEmpty()) {
				throw new IllegalArgumentException("Monthly check-ins do not use appraisal periods.");
			}
			String label = cycleType == null ? "selected" : cycleType.name().replace('_', ' ').toLowerCase();
			throw new IllegalArgumentException(
					"The " + label + " cycle requires exactly " + expectedCount + " appraisal period(s).");
		}
		return parsedStarts.isEmpty() ? null : parsedStarts.get(0);
	}

	private LocalDate validateAppraisalPeriod(PerformanceCycleAppraisalPeriodDTO period, LocalDate cycleStart) {
		LocalDate periodStart = parseDate(period.getStartDate());
		LocalDate periodEnd = parseDate(period.getEndDate());
		if ((periodStart == null) != (periodEnd == null)) {
			throw new IllegalArgumentException("Every appraisal period requires both start and end dates.");
		}
		if (periodStart == null) {
			return null;
		}
		if (periodStart.isAfter(periodEnd)) {
			throw new IllegalArgumentException("Appraisal period start date cannot be after its end date.");
		}
		if (periodStart.isBefore(cycleStart)) {
			throw new IllegalArgumentException("Appraisal periods cannot begin before the performance cycle starts.");
		}
		return periodStart;
	}

	private List<PerformanceCycleAppraisalPeriodDTO> resolveAppraisalPeriods(PerformanceCycleDTO dto,
			PerformanceCycle existingCycle) {
		List<PerformanceCycleAppraisalPeriodDTO> submitted = dto.getAppraisalPeriods();
		if (submitted != null && !submitted.isEmpty()) {
			return submitted.stream()
					.filter(period -> period != null && hasAppraisalDate(period))
					.toList();
		}
		if (dto.getCycleType() == AppraisalCycleType.MONTHLY) {
			return List.of();
		}
		if (hasLegacyAppraisalDate(dto)) {
			PerformanceCycleAppraisalPeriodDTO legacyPeriod = new PerformanceCycleAppraisalPeriodDTO();
			legacyPeriod.setStartDate(dto.getAppraisalStartDate());
			legacyPeriod.setEndDate(dto.getAppraisalEndDate());
			return List.of(legacyPeriod);
		}
		if (existingCycle != null) {
			return toAppraisalPeriodDTOs(existingCycle);
		}
		return List.of();
	}

	private boolean hasAppraisalDate(PerformanceCycleAppraisalPeriodDTO period) {
		return period.getStartDate() != null && !period.getStartDate().isBlank()
				|| period.getEndDate() != null && !period.getEndDate().isBlank();
	}

	private boolean hasLegacyAppraisalDate(PerformanceCycleDTO dto) {
		return dto.getAppraisalStartDate() != null && !dto.getAppraisalStartDate().isBlank()
				|| dto.getAppraisalEndDate() != null && !dto.getAppraisalEndDate().isBlank();
	}

	private List<PerformanceCycleAppraisalPeriodDTO> toAppraisalPeriodDTOs(PerformanceCycle cycle) {
		if (cycle.getAppraisalPeriods() != null && !cycle.getAppraisalPeriods().isEmpty()) {
			return cycle.getAppraisalPeriods().stream().map(period -> {
				PerformanceCycleAppraisalPeriodDTO dto = new PerformanceCycleAppraisalPeriodDTO();
				dto.setStartDate(period.getStartDate() == null ? null : DATE_FORMATTER.format(period.getStartDate()));
				dto.setEndDate(period.getEndDate() == null ? null : DATE_FORMATTER.format(period.getEndDate()));
				return dto;
			}).toList();
		}
		if (cycle.getAppraisalStartDate() == null && cycle.getAppraisalEndDate() == null) {
			return List.of();
		}
		PerformanceCycleAppraisalPeriodDTO legacyPeriod = new PerformanceCycleAppraisalPeriodDTO();
		legacyPeriod.setStartDate(
				cycle.getAppraisalStartDate() == null ? null : DATE_FORMATTER.format(cycle.getAppraisalStartDate()));
		legacyPeriod.setEndDate(
				cycle.getAppraisalEndDate() == null ? null : DATE_FORMATTER.format(cycle.getAppraisalEndDate()));
		return List.of(legacyPeriod);
	}

	private void setAppraisalPeriods(PerformanceCycle cycle, List<PerformanceCycleAppraisalPeriodDTO> periods) {
		List<PerformanceCycleAppraisalPeriod> entities = periods.stream()
				.filter(period -> period != null && hasAppraisalDate(period))
				.map(period -> {
					PerformanceCycleAppraisalPeriod entity = new PerformanceCycleAppraisalPeriod();
					entity.setStartDate(parseDate(period.getStartDate()));
					entity.setEndDate(parseDate(period.getEndDate()));
					return entity;
				})
				.toList();
		cycle.setAppraisalPeriods(new ArrayList<>(entities));
		if (entities.isEmpty()) {
			cycle.setAppraisalStartDate(null);
			cycle.setAppraisalEndDate(null);
		} else {
			cycle.setAppraisalStartDate(entities.get(0).getStartDate());
			cycle.setAppraisalEndDate(entities.get(0).getEndDate());
		}
	}

	private PerformanceCycleDTO toDTO(PerformanceCycle cycle) {
		PerformanceCycleDTO dto = performanceCycleMapper.toDTO(cycle);
		dto.setAppraisalPeriods(toAppraisalPeriodDTOs(cycle));
		return dto;
	}

	private LocalDate validatePeriod(String periodName, String startDate, String endDate,
			LocalDate cycleStart, LocalDate cycleEnd) {
		LocalDate parsedStartDate = parseDate(startDate);
		LocalDate parsedEndDate = parseDate(endDate);
		if ((parsedStartDate == null) != (parsedEndDate == null)) {
			throw new IllegalArgumentException(periodName + " requires both start and end dates.");
		}
		if (parsedStartDate == null) {
			return null;
		}
		if (parsedEndDate != null && parsedStartDate.isAfter(parsedEndDate)) {
			throw new IllegalArgumentException(periodName + " start date cannot be after end date.");
		}
		if (parsedEndDate != null
				&& (parsedStartDate.isBefore(cycleStart) || parsedEndDate.isAfter(cycleEnd))) {
			throw new IllegalArgumentException(periodName + " dates must fall within the performance cycle.");
		}
		return parsedStartDate;
	}

	private LocalDate parseDate(String date) {
		return date == null || date.isBlank() ? null : LocalDate.parse(date, DATE_FORMATTER);
	}
}
