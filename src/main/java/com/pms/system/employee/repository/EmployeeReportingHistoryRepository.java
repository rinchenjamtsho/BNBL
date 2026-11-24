package com.pms.system.employee.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pms.system.pms.entity.EmployeeReportingHistory;

public interface EmployeeReportingHistoryRepository extends JpaRepository<EmployeeReportingHistory, Long> {

	List<EmployeeReportingHistory> findByEmployee_IdAndActiveTrueOrderByEffectiveFromDesc(Long employeeId);
}
