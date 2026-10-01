package com.pms.system.feedbackrequest.service.impl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.mapper.FeedbackRequestMapper;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class FeedbackRequestServiceImpl implements FeedbackRequestService {

	private final FeedbackRequestRepository feedbackRequestRepository;

	private final EmployeeRepository employeeRepository;

	private final GoalSheetRepository goalSheetRepository;

	private final PerformancePlanRepository performancePlanRepository;

	private final PerformanceReviewRepository performanceReviewRepository;

	private final FeedbackRequestMapper feedbackRequestMapper;

	private static final DateTimeFormatter DATE_FORMATTER_WITH_SECONDS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
	private static final DateTimeFormatter DATE_FORMATTER_WITHOUT_SECONDS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

	private LocalDateTime parseDate(String dateString) {
		if (dateString == null || dateString.isEmpty()) {
			return null;
		}
		try {
			return LocalDateTime.parse(dateString, DATE_FORMATTER_WITH_SECONDS);
		} catch (Exception e) {
			try {
				return LocalDateTime.parse(dateString, DATE_FORMATTER_WITHOUT_SECONDS);
			} catch (Exception e2) {
				throw new RuntimeException("Invalid date format: " + dateString + ". Expected yyyy-MM-ddTHH:mm or yyyy-MM-ddTHH:mm:ss");
			}
		}
	}

	@Override
	public FeedbackRequestDTO createFeedbackRequest(FeedbackRequestDTO dto) {

		log.info("Creating feedback request: {}", dto.getRequestCode());

		if (feedbackRequestRepository.existsByRequestCode(dto.getRequestCode())) {
			throw new RuntimeException("Feedback request code already exists: " + dto.getRequestCode());
		}

		FeedbackRequest request = feedbackRequestMapper.toEntity(dto);

		if (dto.getEmployeeId() != null) {
			employeeRepository.findById(dto.getEmployeeId()).ifPresentOrElse(
					employee -> request.setEmployeeId(employee.getId()),
					() -> log.warn("Employee not found with ID: {}, proceeding without employee assignment", dto.getEmployeeId())
			);
		}

		if (dto.getDeadline() != null) {
			request.setDeadline(parseDate(dto.getDeadline()));
		}

		FeedbackRequest savedRequest = feedbackRequestRepository.save(request);

		log.info("Feedback request created successfully. ID: {}", savedRequest.getId());

		return feedbackRequestMapper.toDTO(savedRequest);
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackRequestDTO> getAllFeedbackRequests() {
		return feedbackRequestRepository.findAll().stream().map(request -> {
			FeedbackRequestDTO dto = feedbackRequestMapper.toDTO(request);
			if (request.getContextType() != null && request.getContextId() != null) {
				switch (request.getContextType()) {
					case "GOAL_SHEET":
						goalSheetRepository.findById(request.getContextId()).ifPresent(goalSheet -> {
							dto.setContextTitle(goalSheet.getSheetTitle());
						});
						break;
					case "PERFORMANCE_PLAN":
						performancePlanRepository.findById(request.getContextId()).ifPresent(plan -> {
							dto.setContextTitle(plan.getPlanTitle());
						});
						break;
					case "PERFORMANCE_REVIEW":
						performanceReviewRepository.findById(request.getContextId()).ifPresent(review -> {
							if (review.getPerformancePlanId() != null) {
								performancePlanRepository.findById(review.getPerformancePlanId()).ifPresent(plan -> {
									dto.setContextTitle(plan.getPlanTitle());
								});
							}
						});
						break;
				}
			}
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public FeedbackRequestDTO getFeedbackRequestById(Long id) {
		FeedbackRequest request = feedbackRequestRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Feedback request not found with ID: " + id));
		return feedbackRequestMapper.toDTO(request);
	}

	@Override
	@Transactional(readOnly = true)
	public FeedbackRequestDTO getFeedbackRequestByCode(String requestCode) {
		FeedbackRequest request = feedbackRequestRepository.findByRequestCode(requestCode)
				.orElseThrow(() -> new RuntimeException("Feedback request not found with code: " + requestCode));
		return feedbackRequestMapper.toDTO(request);
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackRequestDTO> getByEmployeeId(Long employeeId) {
		return feedbackRequestRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream()
				.map(feedbackRequestMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackRequestDTO> getByFeedbackType(String feedbackType) {
		return feedbackRequestRepository.findByFeedbackTypeOrderByCreatedAtDesc(feedbackType).stream()
				.map(feedbackRequestMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackRequestDTO> getByStatus(String status) {
		return feedbackRequestRepository.findByStatusOrderByCreatedAtDesc(status).stream()
				.map(feedbackRequestMapper::toDTO).toList();
	}

	@Override
	public FeedbackRequestDTO updateFeedbackRequest(Long id, FeedbackRequestDTO dto) {
		log.info("Updating feedback request ID: {}", id);

		FeedbackRequest request = feedbackRequestRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Feedback request not found with ID: " + id));

		if (dto.getRequestCode() != null && !dto.getRequestCode().equalsIgnoreCase(request.getRequestCode())) {
			if (feedbackRequestRepository.existsByRequestCode(dto.getRequestCode())) {
				throw new RuntimeException("Feedback request code already exists: " + dto.getRequestCode());
			}
		}

		if (dto.getEmployeeId() != null) {
			employeeRepository.findById(dto.getEmployeeId()).ifPresentOrElse(
					employee -> request.setEmployeeId(employee.getId()),
					() -> log.warn("Employee not found with ID: {}, proceeding without employee assignment", dto.getEmployeeId())
			);
		}

		if (dto.getDeadline() != null) {
			request.setDeadline(parseDate(dto.getDeadline()));
		}

		feedbackRequestMapper.updateEntity(dto, request);

		FeedbackRequest updatedRequest = feedbackRequestRepository.save(request);

		log.info("Feedback request updated successfully. ID: {}", updatedRequest.getId());

		return feedbackRequestMapper.toDTO(updatedRequest);
	}

	@Override
	public void updateStatus(Long id, String status) {
		log.info("Updating feedback request status ID: {} to {}", id, status);

		FeedbackRequest request = feedbackRequestRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Feedback request not found with ID: " + id));

		request.setStatus(status);
		feedbackRequestRepository.save(request);

		log.info("Feedback request status updated successfully. ID: {}", id);
	}

	@Override
	public void deleteFeedbackRequest(Long id) {
		log.info("Deleting feedback request ID: {}", id);

		FeedbackRequest request = feedbackRequestRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Feedback request not found with ID: " + id));

		feedbackRequestRepository.delete(request);

		log.info("Feedback request deleted successfully. ID: {}", id);
	}
}
