package com.pms.system.feedback.service;

import java.util.List;

import com.pms.system.pms.dto.FeedbackDTO;

public interface FeedbackService {

	FeedbackDTO createFeedback(FeedbackDTO dto);

	List<FeedbackDTO> getAllFeedback();

	FeedbackDTO getFeedbackById(Long id);

	FeedbackDTO getFeedbackByCode(String feedbackCode);

	List<FeedbackDTO> getByEmployeeId(Long employeeId);

	List<FeedbackDTO> getByReviewerId(Long reviewerId);

	List<FeedbackDTO> getByGoalSheetId(Long goalSheetId);

	List<FeedbackDTO> getByGoalId(Long goalId);

	List<FeedbackDTO> getByFeedbackType(String feedbackType);

	List<FeedbackDTO> getByFeedbackSource(String feedbackSource);

	List<FeedbackDTO> getUnacknowledgedFeedback(Long employeeId);

	FeedbackDTO updateFeedback(Long id, FeedbackDTO dto);

	void acknowledgeFeedback(Long id);

	void deleteFeedback(Long id);
}
