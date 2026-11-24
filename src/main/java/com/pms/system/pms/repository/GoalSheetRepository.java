package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.pms.entity.GoalSheet;

@Repository
public interface GoalSheetRepository extends JpaRepository<GoalSheet, Long> {

	Optional<GoalSheet> findBySheetCode(String sheetCode);

	boolean existsBySheetCode(String sheetCode);

	List<GoalSheet> findByActiveTrueOrderByCreatedAtDesc();

	List<GoalSheet> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);

	List<GoalSheet> findBySupervisorIdOrderByCreatedAtDesc(Long supervisorId);

	List<GoalSheet> findByPerformanceCycleIdOrderByCreatedAtDesc(Long performanceCycleId);

	List<GoalSheet> findByEmployeeIdAndPerformanceCycleId(Long employeeId, Long performanceCycleId);

	List<GoalSheet> findByPerformanceCycleIdAndTemplateCodeAndActiveTrueOrderByCreatedAtDesc(
			Long performanceCycleId, String templateCode);

	List<GoalSheet> findByStatusOrderByCreatedAtDesc(ApplicationStatus status);
}
