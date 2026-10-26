package com.pms.system.feedbackrequest.service;

import java.util.List;

import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.pms.dto.Feedback360NominationDTO;
import com.pms.system.pms.dto.Feedback360NominationOptionsDTO;
import com.pms.system.pms.dto.FeedbackCycleDTO;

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

	FeedbackCycleDTO createAnnual360Cycle(FeedbackCycleDTO cycle, String createdBy);

	List<FeedbackCycleDTO> getAnnual360Cycles();

	String assignAnnual360ForCycle(Long feedbackCycleId, String assignedBy);

	void openAnnual360Cycle(Long feedbackCycleId, String openedBy);

	void openAnnual360Assignment(Long requestId, String openedBy);

	void closeAnnual360Cycle(Long feedbackCycleId, String closedBy);

	void approveAnnual360Results(Long feedbackCycleId, String approvedBy);

	void archiveAnnual360Cycle(Long feedbackCycleId, String archivedBy);

	Feedback360NominationDTO getAnnual360Nominations(Long requestId);

	Feedback360NominationOptionsDTO getAnnual360NominationCandidates(Long requestId);

	void updateAnnual360Nominations(Long requestId, Feedback360NominationDTO nominations);
}
