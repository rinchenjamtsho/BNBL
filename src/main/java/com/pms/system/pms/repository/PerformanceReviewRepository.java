package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.enums.ReviewStatus;
import com.pms.system.enums.ReviewType;
import com.pms.system.pms.entity.PerformanceReview;

@Repository
public interface PerformanceReviewRepository extends JpaRepository<PerformanceReview, Long> {

	List<PerformanceReview> findByPerformancePlanIdOrderByCreatedAtDesc(Long performancePlanId);

	Optional<PerformanceReview> findByPerformancePlanIdAndReviewType(Long performancePlanId, ReviewType reviewType);

	List<PerformanceReview> findByStatusOrderByCreatedAtDesc(ReviewStatus status);

	List<PerformanceReview> findByReviewTypeOrderByCreatedAtDesc(ReviewType reviewType);
}
