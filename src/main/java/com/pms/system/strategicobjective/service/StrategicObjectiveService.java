package com.pms.system.strategicobjective.service;

import java.util.List;

import com.pms.system.pms.dto.StrategicObjectiveDTO;

public interface StrategicObjectiveService {

	StrategicObjectiveDTO createStrategicObjective(StrategicObjectiveDTO dto);

	List<StrategicObjectiveDTO> getAllStrategicObjectives();

	List<StrategicObjectiveDTO> getActiveStrategicObjectives();

	StrategicObjectiveDTO getStrategicObjectiveById(Long id);

	StrategicObjectiveDTO getStrategicObjectiveByCode(String objectiveCode);

	List<StrategicObjectiveDTO> getByBscPerspectiveId(Long bscPerspectiveId);

	List<StrategicObjectiveDTO> getByParentObjectiveId(Long parentObjectiveId);

	List<StrategicObjectiveDTO> getByObjectiveLevelAndYear(String objectiveLevel, Integer targetYear);

	List<StrategicObjectiveDTO> getRootObjectives();

	StrategicObjectiveDTO updateStrategicObjective(Long id, StrategicObjectiveDTO dto);

	void deactivateStrategicObjective(Long id);

	void activateStrategicObjective(Long id);
}
