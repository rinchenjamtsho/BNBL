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

		PerformanceCycle cycle = performanceCycleMapper.toEntity(dto);

		if (dto.getStartDate() != null) {
			cycle.setStartDate(LocalDate.parse(dto.getStartDate(), DATE_FORMATTER));
		}

		if (dto.getEndDate() != null) {
			cycle.setEndDate(LocalDate.parse(dto.getEndDate(), DATE_FORMATTER));
		}

		if (dto.getPlanningStartDate() != null) {
			cycle.setPlanningStartDate(LocalDate.parse(dto.getPlanningStartDate(), DATE_FORMATTER));
		}

		if (dto.getPlanningEndDate() != null) {
			cycle.setPlanningEndDate(LocalDate.parse(dto.getPlanningEndDate(), DATE_FORMATTER));
		}

		if (dto.getMidYearStartDate() != null) {
			cycle.setMidYearStartDate(LocalDate.parse(dto.getMidYearStartDate(), DATE_FORMATTER));
		}

		if (dto.getMidYearEndDate() != null) {
			cycle.setMidYearEndDate(LocalDate.parse(dto.getMidYearEndDate(), DATE_FORMATTER));
		}

		if (dto.getAppraisalStartDate() != null) {
			cycle.setAppraisalStartDate(LocalDate.parse(dto.getAppraisalStartDate(), DATE_FORMATTER));
		}

		if (dto.getAppraisalEndDate() != null) {
			cycle.setAppraisalEndDate(LocalDate.parse(dto.getAppraisalEndDate(), DATE_FORMATTER));
		}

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

		if (dto.getStartDate() != null) {
			cycle.setStartDate(LocalDate.parse(dto.getStartDate(), DATE_FORMATTER));
		}

		if (dto.getEndDate() != null) {
			cycle.setEndDate(LocalDate.parse(dto.getEndDate(), DATE_FORMATTER));
		}

		if (dto.getPlanningStartDate() != null) {
			cycle.setPlanningStartDate(LocalDate.parse(dto.getPlanningStartDate(), DATE_FORMATTER));
		}

		if (dto.getPlanningEndDate() != null) {
			cycle.setPlanningEndDate(LocalDate.parse(dto.getPlanningEndDate(), DATE_FORMATTER));
		}

		if (dto.getMidYearStartDate() != null) {
			cycle.setMidYearStartDate(LocalDate.parse(dto.getMidYearStartDate(), DATE_FORMATTER));
		}

		if (dto.getMidYearEndDate() != null) {
			cycle.setMidYearEndDate(LocalDate.parse(dto.getMidYearEndDate(), DATE_FORMATTER));
		}

		if (dto.getAppraisalStartDate() != null) {
			cycle.setAppraisalStartDate(LocalDate.parse(dto.getAppraisalStartDate(), DATE_FORMATTER));
		}

		if (dto.getAppraisalEndDate() != null) {
			cycle.setAppraisalEndDate(LocalDate.parse(dto.getAppraisalEndDate(), DATE_FORMATTER));
		}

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
}
