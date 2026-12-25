package com.pms.system.pms.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.FeedbackQuestion;

@Repository
public interface FeedbackQuestionRepository extends JpaRepository<FeedbackQuestion, Long> {

	List<FeedbackQuestion> findByActiveTrueOrderByDisplayOrderAscIdAsc();

	List<FeedbackQuestion> findAllByOrderByDisplayOrderAscIdAsc();
}
