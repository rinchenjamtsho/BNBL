package com.pms.system.pms.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.FeedbackCycle;

@Repository
public interface FeedbackCycleRepository extends JpaRepository<FeedbackCycle, Long> {

	List<FeedbackCycle> findAllByOrderByCycleYearDescStartDateDesc();

	boolean existsByCycleNameIgnoreCase(String cycleName);
}
