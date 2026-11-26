package com.pms.system.master.service;

import java.util.List;

import com.pms.system.pms.dto.DesignationGroupingDTO;

public interface DesignationGroupingService {

	List<DesignationGroupingDTO> getAll();

	List<DesignationGroupingDTO> getAllGroupedByTitle();

	DesignationGroupingDTO getById(Long id);

	DesignationGroupingDTO getGroupedById(Long id);

	DesignationGroupingDTO save(DesignationGroupingDTO dto);
}
