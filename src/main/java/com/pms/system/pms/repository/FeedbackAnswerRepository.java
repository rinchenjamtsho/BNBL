package com.pms.system.pms.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.FeedbackAnswer;

@Repository
public interface FeedbackAnswerRepository extends JpaRepository<FeedbackAnswer, Long> {

	List<FeedbackAnswer> findByFeedbackIdOrderByQuestionDisplayOrderAsc(Long feedbackId);

	List<FeedbackAnswer> findByFeedbackIdIn(Collection<Long> feedbackIds);

	boolean existsByQuestionId(Long questionId);

	boolean existsByFeedback_FeedbackTypeIgnoreCase(String feedbackType);
}
