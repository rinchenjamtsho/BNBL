package com.pms.system.goal.service;

import java.util.List;

import com.pms.system.pms.dto.GoalDTO;

public interface GoalService {

	GoalDTO createGoal(GoalDTO dto);

	List<GoalDTO> getAllGoals();

	List<GoalDTO> getActiveGoals();

	GoalDTO getGoalById(Long id);

	GoalDTO getGoalByCode(String goalCode);

	List<GoalDTO> getByGoalSheetId(Long goalSheetId);

	List<GoalDTO> getByStrategicObjectiveId(Long strategicObjectiveId);

	List<GoalDTO> getByOkrId(Long okrId);

	List<GoalDTO> getByBscPerspectiveId(Long bscPerspectiveId);

	GoalDTO updateGoal(Long id, GoalDTO dto);

	void updateProgress(Long id, Double progressPercentage, String progressComment);

	void deactivateGoal(Long id);

	void activateGoal(Long id);
}
