package com.pms.system.performancereview.service;

import java.util.List;

import com.pms.system.pms.dto.PerformanceReviewDTO;
import com.pms.system.pms.dto.RatingDistributionDTO;
import com.pms.system.pms.dto.RatingConvergenceHistoryDTO;

public interface PerformanceReviewService {

	PerformanceReviewDTO createPerformanceReview(PerformanceReviewDTO dto);

	PerformanceReviewDTO updatePerformanceReview(Long id, PerformanceReviewDTO dto);

	PerformanceReviewDTO getPerformanceReviewById(Long id);

	List<PerformanceReviewDTO> getAllPerformanceReviews();

	List<PerformanceReviewDTO> getActivePerformanceReviews();

	List<PerformanceReviewDTO> getByPerformancePlanId(Long performancePlanId);

	void submitSelfAssessment(Long id, Long employeeId, Double rating, String comments, String username);

	void submitOsmReview(Long id, Long reviewerId, String comments, String username);

	void submitHrChiefReview(Long id, Long reviewerId, String comments, String username);

	void submitSupervisorAssessment(Long id, Long supervisorId, Double rating, Double corporateScore,
			String comments, String username);

	boolean canConvergeRating(Long id, Long reviewerId, String username);

	void convergeRating(Long id, Long reviewerId, Double rating, String remarks, String username);

	List<RatingConvergenceHistoryDTO> getRatingConvergenceHistory(Long id);

	List<RatingDistributionDTO> getReleasedRatingDistribution(Long performanceCycleId);

	void signOffByEmployee(Long id, Long employeeId, String username);

	void signOffBySupervisor(Long id, Long supervisorId, String username);

	void releaseFinalRating(Long id, String username);

	void deletePerformanceReview(Long id);

	void deactivatePerformanceReview(Long id);

	void activatePerformanceReview(Long id);
}
