package com.pms.system.feedbackrequest.service.impl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.FeedbackRequestReviewer;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.mapper.FeedbackRequestMapper;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.FeedbackRequestReviewerRepository;
import com.pms.system.pms.repository.FeedbackRepository;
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
	private final FeedbackRequestReviewerRepository reviewerRepository;
	private final FeedbackRepository feedbackRepository;
	private final NotificationService notificationService;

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
		List<Long> reviewerIds = validateReviewers(dto);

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
		saveReviewers(savedRequest, reviewerIds);
		for (Long reviewerId : reviewerIds) {
			notifyReviewer(reviewerId, savedRequest);
		}

		log.info("Feedback request created successfully. ID: {}", savedRequest.getId());

		return toDTO(savedRequest);
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackRequestDTO> getAllFeedbackRequests() {
		return feedbackRequestRepository.findAll().stream().map(request -> {
			FeedbackRequestDTO dto = toDTO(request);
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
		return toDTO(request);
	}

	@Override
	@Transactional(readOnly = true)
	public FeedbackRequestDTO getFeedbackRequestByCode(String requestCode) {
		FeedbackRequest request = feedbackRequestRepository.findByRequestCode(requestCode)
				.orElseThrow(() -> new RuntimeException("Feedback request not found with code: " + requestCode));
		return toDTO(request);
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackRequestDTO> getByEmployeeId(Long employeeId) {
		return feedbackRequestRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream()
				.map(this::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackRequestDTO> getByFeedbackType(String feedbackType) {
		return feedbackRequestRepository.findByFeedbackTypeOrderByCreatedAtDesc(feedbackType).stream()
				.map(this::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackRequestDTO> getByStatus(String status) {
		return feedbackRequestRepository.findByStatusOrderByCreatedAtDesc(status).stream()
				.map(this::toDTO).toList();
	}

	@Override
	public FeedbackRequestDTO updateFeedbackRequest(Long id, FeedbackRequestDTO dto) {
		log.info("Updating feedback request ID: {}", id);

		FeedbackRequest request = feedbackRequestRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Feedback request not found with ID: " + id));
		List<Long> reviewerIds = validateReviewers(dto);
		if (feedbackRepository.existsByFeedbackRequestId(id)) {
			Set<Long> existingReviewerIds = reviewerRepository.findByFeedbackRequestId(id).stream()
					.map(FeedbackRequestReviewer::getReviewerId).collect(java.util.stream.Collectors.toSet());
			if (!existingReviewerIds.equals(new HashSet<>(reviewerIds))) {
				throw new IllegalStateException("Reviewer assignments cannot change after feedback submissions have been received.");
			}
		}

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
		saveReviewers(updatedRequest, reviewerIds);

		log.info("Feedback request updated successfully. ID: {}", updatedRequest.getId());

		return toDTO(updatedRequest);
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
		if (feedbackRepository.existsByFeedbackRequestId(id)) {
			throw new IllegalStateException("A feedback request with submissions is part of the record history and cannot be deleted.");
		}

		reviewerRepository.deleteByFeedbackRequestId(id);
		feedbackRequestRepository.delete(request);

		log.info("Feedback request deleted successfully. ID: {}", id);
	}

	private List<Long> validateReviewers(FeedbackRequestDTO dto) {
		List<Long> reviewerIds = dto.getReviewerIds() == null ? List.of()
				: dto.getReviewerIds().stream().filter(Objects::nonNull).distinct().toList();
		if ("360".equalsIgnoreCase(dto.getFeedbackType()) && reviewerIds.size() < 2) {
			throw new IllegalArgumentException("A 360-degree request must include at least two distinct reviewers.");
		}
		if (dto.getEmployeeId() != null && reviewerIds.contains(dto.getEmployeeId())) {
			throw new IllegalArgumentException("The employee receiving feedback cannot be assigned as their own reviewer.");
		}
		for (Long reviewerId : reviewerIds) {
			if (!employeeRepository.existsById(reviewerId)) {
				throw new IllegalArgumentException("Reviewer employee not found: " + reviewerId);
			}
		}
		return reviewerIds;
	}

	private void saveReviewers(FeedbackRequest request, List<Long> reviewerIds) {
		reviewerRepository.deleteByFeedbackRequestId(request.getId());
		for (Long reviewerId : reviewerIds) {
			FeedbackRequestReviewer assignment = new FeedbackRequestReviewer();
			assignment.setFeedbackRequest(request);
			assignment.setReviewerId(reviewerId);
			reviewerRepository.save(assignment);
		}
	}

	private FeedbackRequestDTO toDTO(FeedbackRequest request) {
		FeedbackRequestDTO dto = feedbackRequestMapper.toDTO(request);
		dto.setReviewerIds(reviewerRepository.findByFeedbackRequestId(request.getId()).stream()
				.map(FeedbackRequestReviewer::getReviewerId).toList());
		return dto;
	}

	private void notifyReviewer(Long reviewerId, FeedbackRequest request) {
		NotificationDTO notification = new NotificationDTO();
		notification.setNotificationCode("NTF" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		notification.setEmployeeId(reviewerId);
		notification.setNotificationType("FEEDBACK_REQUEST");
		notification.setSubject("Feedback requested");
		notification.setMessage("You have been selected to provide " + request.getFeedbackType()
				+ " feedback. Deadline: " + (request.getDeadline() == null ? "not specified" : request.getDeadline()) + ".");
		notification.setLink("/feedback/my");
		notification.setPriority("HIGH");
		notificationService.createNotification(notification);
	}
}
