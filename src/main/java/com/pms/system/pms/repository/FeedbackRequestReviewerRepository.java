package com.pms.system.pms.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.FeedbackRequestReviewer;

@Repository
public interface FeedbackRequestReviewerRepository extends JpaRepository<FeedbackRequestReviewer, Long> {

	List<FeedbackRequestReviewer> findByFeedbackRequestId(Long feedbackRequestId);

	long countByFeedbackRequestIdAndReviewerType(Long feedbackRequestId, String reviewerType);

	List<FeedbackRequestReviewer> findByReviewerId(Long reviewerId);

	boolean existsByFeedbackRequestIdAndReviewerId(Long feedbackRequestId, Long reviewerId);

	void deleteByFeedbackRequestId(Long feedbackRequestId);
}
