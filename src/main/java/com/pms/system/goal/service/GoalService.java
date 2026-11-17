package com.pms.system.goal.service;

import java.util.List;

import com.pms.system.pms.dto.GoalDTO;

public interface GoalService {

	String getNextGoalCode();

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

	GoalDTO saveGoalSheetGoal(Long goalSheetId, GoalDTO dto);

	void acceptGoalObjective(Long goalSheetId, Long goalId);

	void requestGoalObjectiveRevision(Long goalSheetId, Long goalId, String comments);

	void updateGoalRating(Long goalSheetId, Long goalId, Long ratingScaleId);

	void updateGoalSelfAssessment(Long goalSheetId, Long goalId, Long ratingScaleId, String feedback);

	void updateGoalCompletion(Long goalSheetId, Long goalId, Double completionPercentage);

	void submitGoalSheetForAppraisal(Long goalSheetId);

	void submitGoalCompletion(Long goalId);

	void approveGoalCompletion(Long goalId, String comments);

	void returnGoalCompletion(Long goalId, String comments);

	void updateProgress(Long id, Double progressPercentage, String progressComment);

	void deactivateGoal(Long id);

	void activateGoal(Long id);
}
