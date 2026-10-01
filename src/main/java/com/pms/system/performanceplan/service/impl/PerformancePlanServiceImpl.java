package com.pms.system.performanceplan.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.enums.PerformancePlanStatus;
import com.pms.system.performanceplan.service.PerformancePlanService;
import com.pms.system.pms.dto.PerformancePlanDTO;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.mapper.PerformancePlanMapper;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PerformancePlanServiceImpl implements PerformancePlanService {

	private final PerformancePlanRepository performancePlanRepository;
	private final EmployeeRepository employeeRepository;
	private final PerformanceCycleRepository performanceCycleRepository;
	private final PerformancePlanMapper performancePlanMapper;

	@Override
	public PerformancePlanDTO createPerformancePlan(PerformancePlanDTO dto) {
		log.info("Creating performance plan: {}", dto.getPlanTitle());

		PerformancePlan plan = performancePlanMapper.toEntity(dto);

		if (dto.getEmployeeId() != null) {
			employeeRepository.findById(dto.getEmployeeId()).ifPresentOrElse(
					employee -> plan.setEmployeeId(employee.getId()),
					() -> log.warn("Employee not found with ID: {}, proceeding without employee assignment", dto.getEmployeeId())
			);
		}

		if (dto.getPerformanceCycleId() != null) {
			performanceCycleRepository.findById(dto.getPerformanceCycleId()).ifPresentOrElse(
					cycle -> plan.setPerformanceCycleId(cycle.getId()),
					() -> log.warn("Performance cycle not found with ID: {}, proceeding without cycle assignment", dto.getPerformanceCycleId())
			);
		}

		if (plan.getStatus() == null) {
			plan.setStatus(PerformancePlanStatus.DRAFT);
		}

		PerformancePlan savedPlan = performancePlanRepository.save(plan);
		log.info("Performance plan created successfully. ID: {}", savedPlan.getId());

		return performancePlanMapper.toDTO(savedPlan);
	}

	@Override
	public PerformancePlanDTO updatePerformancePlan(Long id, PerformancePlanDTO dto) {
		log.info("Updating performance plan ID: {}", id);

		PerformancePlan plan = performancePlanRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance plan not found with ID: " + id));

		if (dto.getEmployeeId() != null) {
			employeeRepository.findById(dto.getEmployeeId()).ifPresentOrElse(
					employee -> plan.setEmployeeId(employee.getId()),
					() -> log.warn("Employee not found with ID: {}, proceeding without employee assignment", dto.getEmployeeId())
			);
		}

		if (dto.getPerformanceCycleId() != null) {
			performanceCycleRepository.findById(dto.getPerformanceCycleId()).ifPresentOrElse(
					cycle -> plan.setPerformanceCycleId(cycle.getId()),
					() -> log.warn("Performance cycle not found with ID: {}, proceeding without cycle assignment", dto.getPerformanceCycleId())
			);
		}

		performancePlanMapper.updateEntity(dto, plan);

		PerformancePlan updatedPlan = performancePlanRepository.save(plan);
		log.info("Performance plan updated successfully. ID: {}", updatedPlan.getId());

		return performancePlanMapper.toDTO(updatedPlan);
	}

	@Override
	@Transactional(readOnly = true)
	public PerformancePlanDTO getPerformancePlanById(Long id) {
		PerformancePlan plan = performancePlanRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance plan not found with ID: " + id));
		return performancePlanMapper.toDTO(plan);
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformancePlanDTO> getAllPerformancePlans() {
		return performancePlanRepository.findAll().stream().map(plan -> {
			PerformancePlanDTO dto = performancePlanMapper.toDTO(plan);
			if (plan.getPerformanceCycleId() != null) {
				performanceCycleRepository.findById(plan.getPerformanceCycleId()).ifPresent(cycle -> {
					dto.setPerformanceCycleName(cycle.getCycleName());
				});
			}
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformancePlanDTO> getActivePerformancePlans() {
		return performancePlanRepository.findAll().stream().map(performancePlanMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformancePlanDTO> getByEmployeeId(Long employeeId) {
		return performancePlanRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream()
				.map(performancePlanMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformancePlanDTO> getByPerformanceCycleId(Long performanceCycleId) {
		return performancePlanRepository.findByPerformanceCycleIdOrderByCreatedAtDesc(performanceCycleId).stream()
				.map(performancePlanMapper::toDTO).toList();
	}

	@Override
	public void deletePerformancePlan(Long id) {
		log.info("Deleting performance plan ID: {}", id);
		PerformancePlan plan = performancePlanRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance plan not found with ID: " + id));
		performancePlanRepository.delete(plan);
		log.info("Performance plan deleted successfully. ID: {}", id);
	}

	@Override
	public void deactivatePerformancePlan(Long id) {
		PerformancePlan plan = performancePlanRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance plan not found with ID: " + id));
		plan.setStatus(PerformancePlanStatus.COMPLETED);
		performancePlanRepository.save(plan);
		log.info("Performance plan deactivated successfully. ID: {}", id);
	}

	@Override
	public void activatePerformancePlan(Long id) {
		PerformancePlan plan = performancePlanRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance plan not found with ID: " + id));
		plan.setStatus(PerformancePlanStatus.DRAFT);
		performancePlanRepository.save(plan);
		log.info("Performance plan activated successfully. ID: {}", id);
	}
}
