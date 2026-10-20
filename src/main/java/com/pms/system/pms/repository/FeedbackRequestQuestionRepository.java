package com.pms.system.pms.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.FeedbackRequestQuestion;

@Repository
public interface FeedbackRequestQuestionRepository extends JpaRepository<FeedbackRequestQuestion, Long> {

	List<FeedbackRequestQuestion> findByFeedbackRequestIdOrderByDisplayOrderAscIdAsc(Long feedbackRequestId);
}
