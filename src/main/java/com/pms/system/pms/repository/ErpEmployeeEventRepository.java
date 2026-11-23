package com.pms.system.pms.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pms.system.pms.entity.ErpEmployeeEventRecord;

public interface ErpEmployeeEventRepository extends JpaRepository<ErpEmployeeEventRecord, Long> {

	Optional<ErpEmployeeEventRecord> findBySourceEventId(String sourceEventId);

	java.util.List<ErpEmployeeEventRecord> findAllByOrderByReceivedAtDesc();
}
