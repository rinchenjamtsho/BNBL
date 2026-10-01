package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.KeyResult;

@Repository
public interface KeyResultRepository extends JpaRepository<KeyResult, Long> {

	Optional<KeyResult> findByKeyResultCode(String keyResultCode);

	boolean existsByKeyResultCode(String keyResultCode);

	List<KeyResult> findByGoalIdOrderByKeyResultTitleAsc(Long goalId);

	List<KeyResult> findByAchievedTrueOrderByAchievedAtDesc();
}
