package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.enums.CheckInType;
import com.pms.system.pms.entity.PerformanceCheckIn;

@Repository
public interface PerformanceCheckInRepository extends JpaRepository<PerformanceCheckIn, Long> {

	Optional<PerformanceCheckIn> findByCheckInCode(String checkInCode);

	boolean existsByCheckInCode(String checkInCode);

	List<PerformanceCheckIn> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);

	List<PerformanceCheckIn> findBySupervisorIdOrderByCreatedAtDesc(Long supervisorId);

	List<PerformanceCheckIn> findByGoalSheetIdOrderByCreatedAtDesc(Long goalSheetId);

	List<PerformanceCheckIn> findByGoalIdOrderByCreatedAtDesc(Long goalId);

	List<PerformanceCheckIn> findByCheckInTypeOrderByCreatedAtDesc(CheckInType checkInType);
}
