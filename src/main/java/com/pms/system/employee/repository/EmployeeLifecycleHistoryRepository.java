package com.pms.system.employee.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pms.system.pms.entity.EmployeeLifecycleHistory;

public interface EmployeeLifecycleHistoryRepository extends JpaRepository<EmployeeLifecycleHistory, Long> {

	List<EmployeeLifecycleHistory> findByEmployeeIdOrderBySourceChangedAtDescIdDesc(Long employeeId);
}
