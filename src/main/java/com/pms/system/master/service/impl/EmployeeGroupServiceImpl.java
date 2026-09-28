package com.pms.system.master.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import com.pms.system.master.repository.EmployeeGroupRepository;
import com.pms.system.master.service.EmployeeGroupService;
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

}
