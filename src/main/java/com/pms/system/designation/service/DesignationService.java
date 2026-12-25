package com.pms.system.designation.service;

import java.util.List;

import com.pms.system.pms.dto.DesignationDTO;

public interface DesignationService {

	List<DesignationDTO> getAllDesignation();

	DesignationDTO getDesignationByCode(String designationCode);
}
