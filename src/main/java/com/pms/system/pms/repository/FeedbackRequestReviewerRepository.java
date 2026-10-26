package com.pms.system.pms.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.FeedbackRequestReviewer;

@Repository
public interface FeedbackRequestReviewerRepository extends JpaRepository<FeedbackRequestReviewer, Long> {

	List<FeedbackRequestReviewer> findByFeedbackRequestId(Long feedbackRequestId);

	long countByFeedbackRequestIdAndReviewerType(Long feedbackRequestId, String reviewerType);

	List<FeedbackRequestReviewer> findByReviewerId(Long reviewerId);

	@Query("select reviewer from FeedbackRequestReviewer reviewer join fetch reviewer.feedbackRequest "
			+ "where reviewer.reviewerId = :reviewerId")
	List<FeedbackRequestReviewer> findByReviewerIdWithFeedbackRequest(@Param("reviewerId") Long reviewerId);

	boolean existsByFeedbackRequestIdAndReviewerId(Long feedbackRequestId, Long reviewerId);

	@Modifying(flushAutomatically = true)
	@Query("delete from FeedbackRequestReviewer reviewer where reviewer.feedbackRequest.id = :feedbackRequestId")
	void deleteByFeedbackRequestId(@Param("feedbackRequestId") Long feedbackRequestId);
}
