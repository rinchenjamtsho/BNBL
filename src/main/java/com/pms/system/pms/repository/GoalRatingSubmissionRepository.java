package com.pms.system.pms.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.GoalRatingSubmission;

@Repository
public interface GoalRatingSubmissionRepository extends JpaRepository<GoalRatingSubmission, Long> {

	boolean existsByGoalIdAndRaterUsername(Long goalId, String raterUsername);
}
