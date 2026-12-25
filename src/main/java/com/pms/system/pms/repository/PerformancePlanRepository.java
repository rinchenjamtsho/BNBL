package com.pms.system.pms.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.enums.PerformancePlanStatus;
import com.pms.system.pms.entity.PerformancePlan;

@Repository
public interface PerformancePlanRepository extends JpaRepository<PerformancePlan, Long> {

	List<PerformancePlan> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);

	List<PerformancePlan> findByPerformanceCycleIdOrderByCreatedAtDesc(Long performanceCycleId);

	Optional<PerformancePlan> findByEmployeeIdAndPerformanceCycleId(Long employeeId, Long performanceCycleId);

	List<PerformancePlan> findByEmployeeIdInAndPerformanceCycleIdIn(
			Collection<Long> employeeIds, Collection<Long> performanceCycleIds);

	List<PerformancePlan> findByStatusOrderByCreatedAtDesc(PerformancePlanStatus status);
}
