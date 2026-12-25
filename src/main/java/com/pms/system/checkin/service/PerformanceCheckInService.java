package com.pms.system.checkin.service;

import java.util.List;

import com.pms.system.enums.CheckInType;
import com.pms.system.pms.dto.PerformanceCheckInDTO;

public interface PerformanceCheckInService {

	PerformanceCheckInDTO createPerformanceCheckIn(PerformanceCheckInDTO dto);

	List<PerformanceCheckInDTO> getAllPerformanceCheckIns();

	PerformanceCheckInDTO getPerformanceCheckInById(Long id);

	PerformanceCheckInDTO getPerformanceCheckInByCode(String checkInCode);

	List<PerformanceCheckInDTO> getByEmployeeId(Long employeeId);

	List<PerformanceCheckInDTO> getBySupervisorId(Long supervisorId);

	List<PerformanceCheckInDTO> getByGoalSheetId(Long goalSheetId);

	List<PerformanceCheckInDTO> getByGoalId(Long goalId);

	List<PerformanceCheckInDTO> getByCheckInType(CheckInType checkInType);

	PerformanceCheckInDTO updatePerformanceCheckIn(Long id, PerformanceCheckInDTO dto);

	void deletePerformanceCheckIn(Long id);
}
