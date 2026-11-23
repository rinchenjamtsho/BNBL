package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.pms.system.enums.PerformanceCycleStatus;
import com.pms.system.pms.entity.PerformanceCycle;

@Repository
public interface PerformanceCycleRepository extends JpaRepository<PerformanceCycle, Long> {

	Optional<PerformanceCycle> findByCycleCode(String cycleCode);

	boolean existsByCycleCode(String cycleCode);

	List<PerformanceCycle> findByActiveTrueOrderByPerformanceYearDescStartDateDesc();

	List<PerformanceCycle> findAllByOrderByPerformanceYearDescStartDateDesc();

	List<PerformanceCycle> findByPerformanceYearOrderByStartDateDesc(Integer performanceYear);

	Optional<PerformanceCycle> findByStatus(PerformanceCycleStatus status);

	@Query("SELECT pc FROM PerformanceCycle pc WHERE pc.active = true AND pc.status = :status ORDER BY pc.startDate DESC")
	List<PerformanceCycle> findActiveByStatus(PerformanceCycleStatus status);

	@Query("SELECT pc FROM PerformanceCycle pc WHERE pc.active = true AND pc.performanceYear = :year")
	Optional<PerformanceCycle> findActiveByYear(Integer year);
}
