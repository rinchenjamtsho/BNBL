package com.pms.system.pms.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.pms.system.enums.ReviewStatus;
import com.pms.system.enums.ReviewType;
import com.pms.system.pms.entity.PerformanceReview;

@Repository
public interface PerformanceReviewRepository extends JpaRepository<PerformanceReview, Long> {

	List<PerformanceReview> findByPerformancePlanIdOrderByCreatedAtDesc(Long performancePlanId);

	Optional<PerformanceReview> findByPerformancePlanIdAndReviewType(Long performancePlanId, ReviewType reviewType);

	List<PerformanceReview> findByStatusOrderByCreatedAtDesc(ReviewStatus status);

	List<PerformanceReview> findByFinalRatingReleasedAtIsNotNull();

	List<PerformanceReview> findByPerformancePlanIdInAndFinalRatingReleasedAtIsNotNull(
			Collection<Long> performancePlanIds);

	List<PerformanceReview> findByPerformancePlanIdIn(Collection<Long> performancePlanIds);

	@Query("SELECT r FROM PerformanceReview r, PerformancePlan p "
			+ "WHERE r.performancePlanId = p.id AND r.finalRatingReleasedAt IS NOT NULL "
			+ "AND p.performanceCycleId = :performanceCycleId")
	List<PerformanceReview> findReleasedByPerformanceCycleId(
			@Param("performanceCycleId") Long performanceCycleId);

	List<PerformanceReview> findByReviewTypeOrderByCreatedAtDesc(ReviewType reviewType);
}
