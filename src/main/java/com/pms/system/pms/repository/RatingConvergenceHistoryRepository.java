package com.pms.system.pms.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.RatingConvergenceHistory;

@Repository
public interface RatingConvergenceHistoryRepository extends JpaRepository<RatingConvergenceHistory, Long> {

	List<RatingConvergenceHistory> findByPerformanceReviewIdOrderByCreatedAtAscIdAsc(Long performanceReviewId);
}
