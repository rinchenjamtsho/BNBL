package com.pms.system.master.service.impl;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.designation.service.DesignationService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.enums.EmploymentStatus;
import com.pms.system.enums.PerformanceGroup;
import com.pms.system.master.repository.DesignationGroupingRepository;
import com.pms.system.master.repository.EmployeeGroupRepository;
import com.pms.system.master.service.DesignationGroupingService;
import com.pms.system.pms.dto.DesignationDTO;
import com.pms.system.pms.dto.DesignationGroupingDTO;
import com.pms.system.pms.entity.DesignationGrouping;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.EmployeeGroup;
import com.pms.system.pms.mapper.DesignationGroupingMapper;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class DesignationGroupingServiceImpl implements DesignationGroupingService {

	private final DesignationGroupingRepository groupingRepository;
	private final DesignationService designationService;
	private final EmployeeGroupRepository employeeGroupRepository;
	private final EmployeeRepository employeeRepository;
	private final DesignationGroupingMapper groupingMapper;

	@Override
	@Transactional(readOnly = true)
	public List<DesignationGroupingDTO> getAll() {
		return groupingRepository.findAllByOrderByDesignationCodeAsc().stream()
				.map(this::toDto).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public DesignationGroupingDTO getById(Long id) {
		return groupingRepository.findById(id).map(this::toDto)
				.orElseThrow(() -> new IllegalArgumentException("Designation grouping was not found."));
	}

	@Override
	public DesignationGroupingDTO save(DesignationGroupingDTO dto) {
		DesignationDTO designation = designationService.getDesignationByCode(dto.getDesignationCode());
		EmployeeGroup employeeGroup = employeeGroupRepository.findById(dto.getEmployeeGroupId())
				.orElseThrow(() -> new IllegalArgumentException("Select a valid performance group."));
		PerformanceGroup category = PerformanceGroup.from(employeeGroup)
				.orElseThrow(() -> new IllegalArgumentException("Only Group A, B, C, or D can be assigned."));
		if (!Boolean.TRUE.equals(employeeGroup.getActive())) {
			throw new IllegalArgumentException(category.getName() + " is inactive.");
		}

		DesignationGrouping grouping = dto.getId() == null ? new DesignationGrouping()
				: groupingRepository.findById(dto.getId())
						.orElseThrow(() -> new IllegalArgumentException("Designation grouping was not found."));
		if (dto.getId() != null && !Objects.equals(grouping.getDesignationCode(), designation.getDesignationCode())) {
			throw new IllegalArgumentException(
					"An existing mapping cannot be moved to another designation. Create a separate mapping instead.");
		}
		groupingRepository.findByDesignationCode(designation.getDesignationCode())
				.filter(existing -> !existing.getId().equals(dto.getId()))
				.ifPresent(existing -> {
					throw new IllegalArgumentException("A performance group is already configured for this designation.");
				});

		boolean active = dto.getActive() == null || dto.getActive();
		List<Employee> assignedEmployees = employeeRepository
				.findByDesignationCodeIgnoreCase(designation.getDesignationCode());
		if (!active && assignedEmployees.stream().anyMatch(employee ->
				employee.getEmploymentStatus() == null || employee.getEmploymentStatus() == EmploymentStatus.ACTIVE)) {
			throw new IllegalArgumentException(
					"This designation has active employees. Reassign them before deactivating its group mapping.");
		}
		grouping.setDesignationCode(designation.getDesignationCode());
		grouping.setEmployeeGroup(employeeGroup);
		grouping.setActive(active);
		return toDto(groupingRepository.save(grouping));
	}

	private DesignationGroupingDTO toDto(DesignationGrouping grouping) {
		DesignationGroupingDTO dto = groupingMapper.toDto(grouping);
		dto.setDesignationName(designationService.getAllDesignation().stream()
				.filter(designation -> designation.getDesignationCode().equalsIgnoreCase(grouping.getDesignationCode()))
				.map(DesignationDTO::getDesignationName)
				.findFirst()
				.orElse(grouping.getDesignationCode()));
		return dto;
	}
}
