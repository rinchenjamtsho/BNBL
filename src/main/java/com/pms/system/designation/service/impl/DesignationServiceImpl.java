package com.pms.system.designation.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import com.pms.system.designation.repository.DesignationRepository;
import com.pms.system.designation.service.DesignationService;
import com.pms.system.pms.dto.DesignationDTO;
import com.pms.system.pms.mapper.DesignationMapper;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;


@Setter
@Getter
@RequiredArgsConstructor
@Slf4j
@Service
public class DesignationServiceImpl implements DesignationService{
	
	//call the repository
	private final DesignationRepository degDesignationRepository;
	
	private final DesignationMapper designationMapper;
	
	@Override
	public List<DesignationDTO> getAllDesignation() {
		
		log.info("Get all the designation");
		
		return degDesignationRepository.findAll().stream().map(designationMapper :: toDto).toList();
	}

}
