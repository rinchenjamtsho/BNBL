package com.pms.system.goalsheet.service;

import java.util.List;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.pms.dto.GoalSheetDTO;

public interface GoalSheetService {

	GoalSheetDTO createGoalSheet(GoalSheetDTO dto);

	int cascadeToDirectReports(Long goalSheetId);

	List<GoalSheetDTO> getAllGoalSheets();

	List<GoalSheetDTO> getActiveGoalSheets();

	GoalSheetDTO getGoalSheetById(Long id);

	GoalSheetDTO getGoalSheetByCode(String sheetCode);

	List<GoalSheetDTO> getByEmployeeId(Long employeeId);

	List<GoalSheetDTO> getBySupervisorId(Long supervisorId);

	List<GoalSheetDTO> getByPerformanceCycleId(Long performanceCycleId);

	List<GoalSheetDTO> getByStatus(ApplicationStatus status);

	GoalSheetDTO updateGoalSheet(Long id, GoalSheetDTO dto);

	void saveGoalSheetDraft(Long id);

	void submitGoalSheet(Long id);

	void submitCorporateScorecardResults(Long id);

	void approveCorporateScorecardResults(Long id, String comments);

	void reopenCorporateScorecard(Long id, String reason);

	void sendRevisedGoalSheetToEmployee(Long id);

	void approveGoalSheet(Long id, String comments);

	void approveAppraisalStep(Long id, String comments, String approverUsername);

	void requestRevision(Long id, String comments);

	void requestRevisionByEmployee(Long id, String comments);

	void acceptGoalSheet(Long id);

	void extendDeadline(Long id, String newDeadline);

	void deactivateGoalSheet(Long id);

	void activateGoalSheet(Long id);
}
