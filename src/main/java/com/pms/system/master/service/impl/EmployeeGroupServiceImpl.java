package com.pms.system.master.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import com.pms.system.master.repository.EmployeeGroupRepository;
import com.pms.system.master.service.EmployeeGroupService;
import com.pms.system.enums.PerformanceGroup;
import org.springframework.transaction.annotation.Transactional;
import com.pms.system.pms.dto.EmployeeGroupDTO;
import com.pms.system.pms.mapper.EmployeeGroupMapper;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@AllArgsConstructor
@Slf4j
@Service
public class EmployeeGroupServiceImpl implements EmployeeGroupService {
	
	
	//call the repo and service
	private final EmployeeGroupRepository employeeGroupRepository;
	private final EmployeeGroupMapper employeeGroupMapper;
	
	@Override
	public List<EmployeeGroupDTO> getAllEmployeeGroup() {

		log.info("Get all employee Group");
		
		return employeeGroupRepository.findAll().stream().map(employeeGroupMapper:: toDto).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<EmployeeGroupDTO> getPerformanceGroups() {
		java.util.EnumMap<PerformanceGroup, com.pms.system.pms.entity.EmployeeGroup> categories =
				new java.util.EnumMap<>(PerformanceGroup.class);
		employeeGroupRepository.findAll().stream().sorted(java.util.Comparator.comparing(
				com.pms.system.pms.entity.EmployeeGroup::getId)).forEach(group ->
						PerformanceGroup.from(group).ifPresent(category -> categories.putIfAbsent(category, group)));
		return java.util.Arrays.stream(PerformanceGroup.values())
				.map(categories::get)
				.filter(java.util.Objects::nonNull)
				.map(employeeGroupMapper::toDto)
				.toList();
	}

}
