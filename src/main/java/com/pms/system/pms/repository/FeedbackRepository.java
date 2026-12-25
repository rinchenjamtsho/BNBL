package com.pms.system.pms.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.Feedback;

@Repository
public interface FeedbackRepository extends JpaRepository<Feedback, Long> {

	Optional<Feedback> findByFeedbackCode(String feedbackCode);

	boolean existsByFeedbackCode(String feedbackCode);

	List<Feedback> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);

	List<Feedback> findByEmployeeIdInAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
			Collection<Long> employeeIds, LocalDateTime start, LocalDateTime end);

	List<Feedback> findByReviewerIdOrderByCreatedAtDesc(Long reviewerId);

	List<Feedback> findByFeedbackRequestId(Long feedbackRequestId);

	boolean existsByFeedbackRequestId(Long feedbackRequestId);

	boolean existsByFeedbackRequestIdAndReviewerId(Long feedbackRequestId, Long reviewerId);

	List<Feedback> findByGoalSheetIdOrderByCreatedAtDesc(Long goalSheetId);

	List<Feedback> findByGoalIdOrderByCreatedAtDesc(Long goalId);

	List<Feedback> findByFeedbackTypeOrderByCreatedAtDesc(String feedbackType);

	List<Feedback> findByFeedbackSourceOrderByCreatedAtDesc(String feedbackSource);

	List<Feedback> findByEmployeeIdAndAcknowledgedFalseOrderByCreatedAtAsc(Long employeeId);
}
