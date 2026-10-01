package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.Calibration;

@Repository
public interface CalibrationRepository extends JpaRepository<Calibration, Long> {

	List<Calibration> findByStatusOrderByCreatedAtDesc(String status);

	List<Calibration> findByCalibratedByOrderByCalibratedAtDesc(String calibratedBy);
}
