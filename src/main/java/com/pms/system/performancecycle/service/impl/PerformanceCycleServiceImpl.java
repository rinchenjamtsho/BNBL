package com.pms.system.performancecycle.service.impl;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.enums.PerformanceCycleStatus;
import com.pms.system.performancecycle.service.PerformanceCycleService;
import com.pms.system.pms.dto.PerformanceCycleDTO;
import com.pms.system.pms.entity.PerformanceCycle;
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

		validateDates(dto);

		PerformanceCycle cycle = performanceCycleMapper.toEntity(dto);

		if (cycle.getActive() == null) {
			cycle.setActive(true);
		}
		if (cycle.getCycleType() == null) {
			cycle.setCycleType(com.pms.system.enums.AppraisalCycleType.ANNUAL);
		}

		if (cycle.getStatus() == null) {
			cycle.setStatus(PerformanceCycleStatus.DRAFT);
		}

		PerformanceCycle savedCycle = performanceCycleRepository.save(cycle);

		log.info("Performance cycle created successfully. ID: {}", savedCycle.getId());

		return performanceCycleMapper.toDTO(savedCycle);
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceCycleDTO> getAllPerformanceCycles() {
		return performanceCycleRepository.findAll().stream().map(performanceCycleMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceCycleDTO> getActivePerformanceCycles() {
		return performanceCycleRepository.findByActiveTrueOrderByPerformanceYearDescStartDateDesc().stream()
				.map(performanceCycleMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public PerformanceCycleDTO getPerformanceCycleById(Long id) {
		PerformanceCycle cycle = performanceCycleRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance cycle not found with ID: " + id));
		return performanceCycleMapper.toDTO(cycle);
	}

	@Override
	@Transactional(readOnly = true)
	public PerformanceCycleDTO getPerformanceCycleByCode(String cycleCode) {
		PerformanceCycle cycle = performanceCycleRepository.findByCycleCode(cycleCode)
				.orElseThrow(() -> new RuntimeException("Performance cycle not found with code: " + cycleCode));
		return performanceCycleMapper.toDTO(cycle);
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceCycleDTO> getByPerformanceYear(Integer performanceYear) {
		return performanceCycleRepository.findByPerformanceYearOrderByStartDateDesc(performanceYear).stream()
				.map(performanceCycleMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public PerformanceCycleDTO getByStatus(PerformanceCycleStatus status) {
		PerformanceCycle cycle = performanceCycleRepository.findByStatus(status)
				.orElseThrow(() -> new RuntimeException("Performance cycle not found with status: " + status));
		return performanceCycleMapper.toDTO(cycle);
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

		validateDates(dto);

		performanceCycleMapper.updateEntity(dto, cycle);

		PerformanceCycle updatedCycle = performanceCycleRepository.save(cycle);

		log.info("Performance cycle updated successfully. ID: {}", updatedCycle.getId());

		return performanceCycleMapper.toDTO(updatedCycle);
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
	private void validateDates(PerformanceCycleDTO dto) {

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
		LocalDate appraisalStart = validatePeriod("Appraisal", dto.getAppraisalStartDate(),
				dto.getAppraisalEndDate(), startDate, endDate);
		if (planningStart != null && midYearStart != null && planningStart.isAfter(midYearStart)) {
			throw new IllegalArgumentException("Goal planning must begin before the mid-year review.");
		}
		if (planningEnd != null && midYearStart != null && planningEnd.isAfter(midYearStart)) {
			throw new IllegalArgumentException("Goal planning must end before the mid-year review begins.");
		}
		if (midYearEnd != null && appraisalStart != null && midYearEnd.isAfter(appraisalStart)) {
			throw new IllegalArgumentException("The mid-year review must end before the appraisal begins.");
		}
		if (midYearEnd == null && planningEnd != null && appraisalStart != null
				&& planningEnd.isAfter(appraisalStart)) {
			throw new IllegalArgumentException("Goal planning must end before the appraisal begins.");
		}
	}

	private LocalDate validatePeriod(String periodName, String startDate, String endDate,
			LocalDate cycleStart, LocalDate cycleEnd) {
		LocalDate parsedStartDate = parseDate(startDate);
		LocalDate parsedEndDate = parseDate(endDate);
		if ((parsedStartDate == null) != (parsedEndDate == null)) {
			throw new IllegalArgumentException(periodName + " requires both start and end dates.");
		}
		if (parsedStartDate != null && parsedStartDate.isAfter(parsedEndDate)) {
			throw new IllegalArgumentException(periodName + " start date cannot be after end date.");
		}
		if (parsedStartDate != null
				&& (parsedStartDate.isBefore(cycleStart) || parsedEndDate.isAfter(cycleEnd))) {
			throw new IllegalArgumentException(periodName + " dates must fall within the performance cycle.");
		}
		return parsedStartDate;
	}

	private LocalDate parseDate(String date) {
		return date == null || date.isBlank() ? null : LocalDate.parse(date, DATE_FORMATTER);
	}
}
