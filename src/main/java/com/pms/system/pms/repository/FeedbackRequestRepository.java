package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.FeedbackRequest;

@Repository
public interface FeedbackRequestRepository extends JpaRepository<FeedbackRequest, Long> {

	Optional<FeedbackRequest> findByRequestCode(String requestCode);

	boolean existsByRequestCode(String requestCode);

	List<FeedbackRequest> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);

	List<FeedbackRequest> findByFeedbackTypeOrderByCreatedAtDesc(String feedbackType);

	List<FeedbackRequest> findByContextTypeAndContextIdAndFeedbackType(String contextType, Long contextId,
			String feedbackType);

	Optional<FeedbackRequest> findFirstByContextTypeAndContextIdAndFeedbackType(String contextType, Long contextId,
			String feedbackType);

	List<FeedbackRequest> findByStatusOrderByCreatedAtDesc(String status);
}
