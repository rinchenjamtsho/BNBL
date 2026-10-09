package com.pms.system.master.service;

import java.util.List;

import com.pms.system.pms.dto.DesignationGroupingDTO;

public interface DesignationGroupingService {

	List<DesignationGroupingDTO> getAll();

	DesignationGroupingDTO getById(Long id);

	DesignationGroupingDTO save(DesignationGroupingDTO dto);
}
