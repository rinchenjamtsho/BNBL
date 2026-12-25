package com.pms.system.performanceplan.service;

import java.util.List;

import com.pms.system.pms.dto.PerformancePlanDTO;

public interface PerformancePlanService {

	PerformancePlanDTO createPerformancePlan(PerformancePlanDTO dto);

	PerformancePlanDTO updatePerformancePlan(Long id, PerformancePlanDTO dto);

	PerformancePlanDTO getPerformancePlanById(Long id);

	List<PerformancePlanDTO> getAllPerformancePlans();

	List<PerformancePlanDTO> getActivePerformancePlans();

	List<PerformancePlanDTO> getByEmployeeId(Long employeeId);

	List<PerformancePlanDTO> getByPerformanceCycleId(Long performanceCycleId);

	void deletePerformancePlan(Long id);

	void deactivatePerformancePlan(Long id);

	void activatePerformancePlan(Long id);
}
