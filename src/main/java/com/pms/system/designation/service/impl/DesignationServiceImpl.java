package com.pms.system.designation.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.designation.service.DesignationService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.dto.DesignationDTO;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DesignationServiceImpl implements DesignationService {

	private final EmployeeRepository employeeRepository;

	@Override
	public List<DesignationDTO> getAllDesignation() {
		return employeeRepository.findDistinctDesignations().stream().map(designation -> {
			DesignationDTO dto = new DesignationDTO();
			dto.setDesignationCode(designation.getDesignationCode());
			dto.setDesignationName(designation.getDesignationName());
			return dto;
		}).toList();
	}

	@Override
	public DesignationDTO getDesignationByCode(String designationCode) {
		return getAllDesignation().stream()
				.filter(designation -> designation.getDesignationCode().equalsIgnoreCase(designationCode))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Designation not found with code: " + designationCode));
	}
}
