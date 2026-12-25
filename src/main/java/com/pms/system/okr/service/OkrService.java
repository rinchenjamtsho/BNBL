package com.pms.system.okr.service;

import java.util.List;

import com.pms.system.pms.dto.OkrDTO;

public interface OkrService {

	OkrDTO createOkr(OkrDTO dto);

	List<OkrDTO> getAllOkrs();

	List<OkrDTO> getActiveOkrs();

	OkrDTO getOkrById(Long id);

	OkrDTO getOkrByCode(String okrCode);

	List<OkrDTO> getByStrategicObjectiveId(Long strategicObjectiveId);

	List<OkrDTO> getByDepartmentCode(String departmentCode);

	OkrDTO updateOkr(Long id, OkrDTO dto);

	void updateProgress(Long id, Double progressPercentage);

	void deactivateOkr(Long id);

	void activateOkr(Long id);
}
