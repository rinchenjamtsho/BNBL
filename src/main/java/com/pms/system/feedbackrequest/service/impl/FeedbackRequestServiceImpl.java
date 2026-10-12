package com.pms.system.feedbackrequest.service.impl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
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
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.mapper.FeedbackRequestMapper;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.FeedbackRequestReviewerRepository;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;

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

	private final PerformanceCycleRepository performanceCycleRepository;

	private final FeedbackRequestMapper feedbackRequestMapper;

	private final SecureRandom secureRandom = new SecureRandom();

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

	@Override
	public String assignAnnual360ForCycle(Long performanceCycleId, String assignedBy) {
		PerformanceCycle cycle = performanceCycleRepository.findById(performanceCycleId)
				.filter(item -> Boolean.TRUE.equals(item.getActive()))
				.orElseThrow(() -> new IllegalArgumentException("Select an active performance cycle."));
		List<PerformancePlan> plans = performancePlanRepository
				.findByPerformanceCycleIdOrderByCreatedAtDesc(cycle.getId());
		int created = 0;
		int alreadyAssigned = 0;
		int missingYearEndReview = 0;

		for (PerformancePlan plan : plans) {
			Employee subject = employeeRepository.findById(plan.getEmployeeId())
					.orElseThrow(() -> new IllegalStateException(
							"Performance plan " + plan.getId() + " refers to a missing employee."));
			String group = performanceGroup(subject);
			if (!"A".equals(group) && !"B".equals(group)) {
				continue;
			}
			if (subject.getEmploymentStatus() != null
					&& subject.getEmploymentStatus() != com.pms.system.enums.EmploymentStatus.ACTIVE) {
				continue;
			}
			PerformanceReview review = performanceReviewRepository
					.findByPerformancePlanIdAndReviewType(plan.getId(), com.pms.system.enums.ReviewType.YEAR_END)
					.orElse(null);
			if (review == null) {
				missingYearEndReview++;
				continue;
			}
			if (review.getFinalRatingReleasedAt() != null) {
				throw new IllegalStateException("360 reviewers cannot be reassigned after a final rating is released for "
						+ subject.getEmployeeCode() + ".");
			}
			List<ReviewerPick> selectedReviewers = selectReviewers(subject, group);
			List<FeedbackRequest> matchingRequests = feedbackRequestRepository
					.findByContextTypeAndContextIdAndFeedbackType("PERFORMANCE_REVIEW", review.getId(), "360");
			if (matchingRequests.size() > 1) {
				throw new IllegalStateException("Multiple 360 requests already exist for " + subject.getEmployeeCode()
						+ " in cycle " + cycle.getCycleName() + ".");
			}
			FeedbackRequest request = matchingRequests.isEmpty() ? null : matchingRequests.get(0);
			if (request != null && feedbackRepository.existsByFeedbackRequestId(request.getId())) {
				if (!hasRequiredAssignments(request.getId(), group)) {
					throw new IllegalStateException("360 feedback has already been submitted for "
							+ subject.getEmployeeCode() + ", but its reviewer assignment does not match Group "
							+ group + " requirements. Preserve the submitted responses and resolve this assignment manually.");
				}
				alreadyAssigned++;
				continue;
			}
			if (request == null) {
				request = new FeedbackRequest();
				request.setRequestCode("360-" + UUID.randomUUID().toString().replace("-", "").substring(0, 24));
				request.setEmployeeId(subject.getId());
				request.setContextType("PERFORMANCE_REVIEW");
				request.setContextId(review.getId());
				request.setFeedbackType("360");
				request.setStatus("PENDING");
				request.setCreatedBy(assignedBy);
				LocalDateTime deadline = cycle.getAppraisalEndDate() == null
						? cycle.getEndDate().atTime(23, 59, 59)
						: cycle.getAppraisalEndDate().atTime(23, 59, 59);
				request.setDeadline(deadline);
				request = feedbackRequestRepository.save(request);
			} else {
				reviewerRepository.deleteByFeedbackRequestId(request.getId());
				request.setStatus("PENDING");
				feedbackRequestRepository.save(request);
			}
			saveCategorizedReviewers(request, selectedReviewers);
			for (ReviewerPick reviewer : selectedReviewers) {
				notifyReviewer(reviewer.employeeId(), reviewer.role(), request);
			}
			created++;
		}

		return "Annual 360 assignment completed for " + cycle.getCycleName() + ": " + created
				+ " new assignments, " + alreadyAssigned + " already assigned, " + missingYearEndReview
				+ " Group A/B employees skipped because no year-end appraisal exists.";
	}

	private List<ReviewerPick> selectReviewers(Employee subject, String group) {
		if (subject.getDepartment() == null || subject.getEmployeeGroup() == null) {
			throw new IllegalStateException("Employee " + subject.getEmployeeCode()
					+ " must have a department and employee group before 360 reviewers can be assigned.");
		}
		List<Employee> cohort = employeeRepository.findByDepartmentId(subject.getDepartment().getId()).stream()
				.filter(candidate -> !candidate.getId().equals(subject.getId()))
				.filter(candidate -> candidate.getEmploymentStatus() == null
						|| candidate.getEmploymentStatus() == com.pms.system.enums.EmploymentStatus.ACTIVE)
				.filter(candidate -> candidate.getEmployeeGroup() != null
						&& subject.getEmployeeGroup().getId().equals(candidate.getEmployeeGroup().getId()))
				.toList();
		List<Employee> directReports = employeeRepository.findByManagerId(subject.getId()).stream()
				.filter(candidate -> candidate.getEmploymentStatus() == null
						|| candidate.getEmploymentStatus() == com.pms.system.enums.EmploymentStatus.ACTIVE)
				.toList();
		List<ReviewerPick> result = new ArrayList<>();
		if ("A".equals(group)) {
			pick(directReports, 10, subject, "SUBORDINATE", result);
			return result;
		}

		List<Employee> peers = cohort.stream()
				.filter(candidate -> directReports.stream().noneMatch(report -> report.getId().equals(candidate.getId())))
				.toList();
		pick(peers, 3, subject, "PEER", result);
		pick(directReports, 3, subject, "SUBORDINATE", result);
		Set<Long> alreadyPicked = result.stream().map(ReviewerPick::employeeId)
				.collect(java.util.stream.Collectors.toSet());
		List<Employee> supervisors = cohort.stream()
				.filter(candidate -> !alreadyPicked.contains(candidate.getId()))
				.filter(candidate -> employeeRepository.countByManagerId(candidate.getId()) > 0)
				.toList();
		pick(supervisors, 3, subject, "SUPERVISOR", result);
		return result;
	}

	private void pick(List<Employee> candidates, int count, Employee subject, String role,
			List<ReviewerPick> selected) {
		Set<Long> alreadyPicked = selected.stream().map(ReviewerPick::employeeId)
				.collect(java.util.stream.Collectors.toSet());
		List<Employee> available = candidates.stream()
				.filter(candidate -> !candidate.getId().equals(subject.getId()))
				.filter(candidate -> !alreadyPicked.contains(candidate.getId()))
				.collect(java.util.stream.Collectors.toCollection(ArrayList::new));
		if (available.size() < count) {
			throw new IllegalStateException("Cannot assign Group " + performanceGroup(subject) + " 360 reviewers for "
					+ subject.getEmployeeCode() + ": requires " + count + " " + role.toLowerCase()
					+ " reviewers but only " + available.size() + " eligible employees are available.");
		}
		Collections.shuffle(available, secureRandom);
		available.stream().limit(count)
				.map(candidate -> new ReviewerPick(candidate.getId(), role))
				.forEach(selected::add);
	}

	private boolean hasRequiredAssignments(Long requestId, String group) {
		if ("A".equals(group)) {
			return reviewerRepository.countByFeedbackRequestIdAndReviewerType(requestId, "SUBORDINATE") == 10
					&& reviewerRepository.findByFeedbackRequestId(requestId).size() == 10;
		}
		return reviewerRepository.countByFeedbackRequestIdAndReviewerType(requestId, "PEER") == 3
				&& reviewerRepository.countByFeedbackRequestIdAndReviewerType(requestId, "SUBORDINATE") == 3
				&& reviewerRepository.countByFeedbackRequestIdAndReviewerType(requestId, "SUPERVISOR") == 3
				&& reviewerRepository.findByFeedbackRequestId(requestId).size() == 9;
	}

	private String performanceGroup(Employee employee) {
		if (employee.getEmployeeGroup() == null) {
			return "";
		}
		String identity = ((employee.getEmployeeGroup().getGroupCode() == null ? "" : employee.getEmployeeGroup().getGroupCode())
				+ " " + (employee.getEmployeeGroup().getGroupName() == null ? "" : employee.getEmployeeGroup().getGroupName()))
				.toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z0-9]+", " ").trim();
		if (identity.matches("(^|.* )A( .*|$)") || identity.contains("GROUP A")) {
			return "A";
		}
		if (identity.matches("(^|.* )B( .*|$)") || identity.contains("GROUP B")) {
			return "B";
		}
		return "";
	}

	private void saveCategorizedReviewers(FeedbackRequest request, List<ReviewerPick> reviewers) {
		reviewerRepository.deleteByFeedbackRequestId(request.getId());
		for (ReviewerPick reviewer : reviewers) {
			FeedbackRequestReviewer assignment = new FeedbackRequestReviewer();
			assignment.setFeedbackRequest(request);
			assignment.setReviewerId(reviewer.employeeId());
			assignment.setReviewerType(reviewer.role());
			reviewerRepository.save(assignment);
		}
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

	private record ReviewerPick(Long employeeId, String role) {
	}

	private List<Long> validateReviewers(FeedbackRequestDTO dto) {
		List<Long> reviewerIds = dto.getReviewerIds() == null ? List.of()
				: dto.getReviewerIds().stream().filter(Objects::nonNull).distinct().toList();
		if (reviewerIds.isEmpty()) {
			throw new IllegalArgumentException("A feedback request must have at least one assigned reviewer.");
		}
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

	private FeedbackRequestDTO toDTO(FeedbackRequest request) {
		FeedbackRequestDTO dto = feedbackRequestMapper.toDTO(request);
		List<FeedbackRequestReviewer> assignments = reviewerRepository.findByFeedbackRequestId(request.getId());
		dto.setReviewerIds(assignments.stream().map(FeedbackRequestReviewer::getReviewerId).toList());
		dto.setAssignedReviewerCount(assignments.size());
		dto.setResponsesReceived((int) feedbackRepository.findByFeedbackRequestId(request.getId()).stream()
				.map(com.pms.system.pms.entity.Feedback::getReviewerId).filter(Objects::nonNull).distinct().count());
		dto.setReviewerMixSummary(assignments.stream().map(FeedbackRequestReviewer::getReviewerType)
				.filter(Objects::nonNull)
				.collect(java.util.stream.Collectors.groupingBy(type -> type, java.util.TreeMap::new,
						java.util.stream.Collectors.counting()))
				.entrySet().stream().map(entry -> entry.getKey() + ": " + entry.getValue())
				.collect(java.util.stream.Collectors.joining(", ")));
		return dto;
	}

	private void notifyReviewer(Long reviewerId, String reviewerRole, FeedbackRequest request) {
		NotificationDTO notification = new NotificationDTO();
		notification.setNotificationCode("NTF" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		notification.setEmployeeId(reviewerId);
		notification.setNotificationType("FEEDBACK_REQUEST");
		notification.setSubject("Feedback requested");
		notification.setMessage("You have been selected as a " + reviewerRole.toLowerCase()
				+ " to provide " + request.getFeedbackType()
				+ " feedback. Deadline: " + (request.getDeadline() == null ? "not specified" : request.getDeadline()) + ".");
		notification.setLink("/feedback/my");
		notification.setPriority("HIGH");
		notificationService.createNotification(notification);
	}

	private void notifyReviewer(Long reviewerId, FeedbackRequest request) {
		notifyReviewer(reviewerId, "reviewer", request);
	}
}
