package com.pms.system.performancecycle.service;

import java.util.List;

import com.pms.system.enums.PerformanceCycleStatus;
import com.pms.system.pms.dto.PerformanceCycleDTO;

public interface PerformanceCycleService {

	PerformanceCycleDTO createPerformanceCycle(PerformanceCycleDTO dto);

	List<PerformanceCycleDTO> getAllPerformanceCycles();

	List<PerformanceCycleDTO> getActivePerformanceCycles();

	PerformanceCycleDTO getPerformanceCycleById(Long id);

	PerformanceCycleDTO getPerformanceCycleByCode(String cycleCode);

	List<PerformanceCycleDTO> getByPerformanceYear(Integer performanceYear);

	PerformanceCycleDTO getByStatus(PerformanceCycleStatus status);

	PerformanceCycleDTO updatePerformanceCycle(Long id, PerformanceCycleDTO dto);

	void updateStatus(Long id, PerformanceCycleStatus status);

	void deactivatePerformanceCycle(Long id);

	void activatePerformanceCycle(Long id);
}
