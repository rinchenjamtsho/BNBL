package com.pms.system.feedbackrequest.service;

import java.util.List;

import com.pms.system.pms.dto.FeedbackRequestDTO;

public interface FeedbackRequestService {

	FeedbackRequestDTO createFeedbackRequest(FeedbackRequestDTO dto);

	List<FeedbackRequestDTO> getAllFeedbackRequests();

	FeedbackRequestDTO getFeedbackRequestById(Long id);

	FeedbackRequestDTO getFeedbackRequestByCode(String requestCode);

	List<FeedbackRequestDTO> getByEmployeeId(Long employeeId);

	List<FeedbackRequestDTO> getByFeedbackType(String feedbackType);

	List<FeedbackRequestDTO> getByStatus(String status);

	FeedbackRequestDTO updateFeedbackRequest(Long id, FeedbackRequestDTO dto);

	void updateStatus(Long id, String status);

	void deleteFeedbackRequest(Long id);

	String assignAnnual360ForCycle(Long performanceCycleId, String assignedBy);
}
