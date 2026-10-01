package com.pms.system.performancereview.service;

import java.util.List;

import com.pms.system.pms.dto.PerformanceReviewDTO;

public interface PerformanceReviewService {

	PerformanceReviewDTO createPerformanceReview(PerformanceReviewDTO dto);

	PerformanceReviewDTO updatePerformanceReview(Long id, PerformanceReviewDTO dto);

	PerformanceReviewDTO getPerformanceReviewById(Long id);

	List<PerformanceReviewDTO> getAllPerformanceReviews();

	List<PerformanceReviewDTO> getActivePerformanceReviews();

	List<PerformanceReviewDTO> getByPerformancePlanId(Long performancePlanId);

	void deletePerformanceReview(Long id);

	void deactivatePerformanceReview(Long id);

	void activatePerformanceReview(Long id);
}
