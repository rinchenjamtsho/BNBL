package com.pms.system.feedbackrequest.service.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.security.SecureRandom;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.enums.EmploymentStatus;
import com.pms.system.enums.PerformanceGroup;
import com.pms.system.enums.AppraisalCycleType;
import com.pms.system.enums.PerformanceCycleStatus;
import com.pms.system.master.repository.DesignationGroupingRepository;
import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.feedback.service.FeedbackQuestionService;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.pms.dto.Feedback360NominationDTO;
import com.pms.system.pms.dto.Feedback360NominationOptionsDTO;
import com.pms.system.pms.dto.FeedbackCycleDTO;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.FeedbackCycle;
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
import com.pms.system.pms.repository.FeedbackQuestionRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.FeedbackCycleRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class FeedbackRequestServiceImpl implements FeedbackRequestService {

	private static final int EXECUTIVE_EXTERNAL_RATER_COUNT = 10;
	private final SecureRandom reviewerRandom = new SecureRandom();

	private final FeedbackRequestRepository feedbackRequestRepository;
	private final FeedbackRequestReviewerRepository reviewerRepository;
	private final FeedbackRepository feedbackRepository;
	private final FeedbackQuestionRepository feedbackQuestionRepository;
	private final FeedbackQuestionService feedbackQuestionService;
	private final NotificationService notificationService;

	private final EmployeeRepository employeeRepository;
	private final DesignationGroupingRepository designationGroupingRepository;

	private final GoalSheetRepository goalSheetRepository;

	private final PerformancePlanRepository performancePlanRepository;

	private final PerformanceReviewRepository performanceReviewRepository;

	private final PerformanceCycleRepository performanceCycleRepository;

	private final FeedbackCycleRepository feedbackCycleRepository;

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
					case "FEEDBACK_CYCLE":
						feedbackCycleRepository.findById(request.getContextId()).ifPresent(cycle -> {
							dto.setContextTitle(cycle.getCycleName());
						});
						break;
					case "PERFORMANCE_CYCLE":
						performanceCycleRepository.findById(request.getContextId()).ifPresent(cycle -> {
							dto.setContextTitle(cycle.getCycleName());
						});
						break;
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
	@Transactional(readOnly = true)
	public List<FeedbackCycleDTO> getAnnual360Cycles() {
		return performanceCycleRepository.findByActiveTrueOrderByPerformanceYearDescStartDateDesc().stream()
				.filter(cycle -> cycle.getStatus() == PerformanceCycleStatus.PLANNING_OPEN)
				.filter(cycle -> cycle.getCycleType() == null || cycle.getCycleType() == AppraisalCycleType.ANNUAL)
				.map(this::toCycleDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public boolean isAnnual360ResultsApproved(String contextType, Long cycleId) {
		if ("PERFORMANCE_CYCLE".equalsIgnoreCase(contextType)) {
			return performanceCycleRepository.findById(cycleId)
					.filter(cycle -> cycle.getCycleType() == AppraisalCycleType.ANNUAL)
					.map(cycle -> "RESULTS_APPROVED".equalsIgnoreCase(cycle.getAnnual360Status())
							|| "ARCHIVED".equalsIgnoreCase(cycle.getAnnual360Status()))
					.orElse(false);
		}
		if ("FEEDBACK_CYCLE".equalsIgnoreCase(contextType)) {
			return feedbackCycleRepository.findById(cycleId)
					.map(cycle -> "RESULTS_APPROVED".equalsIgnoreCase(cycle.getStatus())
							|| "ARCHIVED".equalsIgnoreCase(cycle.getStatus()))
					.orElse(false);
		}
		return false;
	}

	@Override
	public String assignAnnual360ForCycle(Long feedbackCycleId, String assignedBy) {
		Annual360CycleContext cycle = getAnnual360Cycle(feedbackCycleId);
		if (cycle.performanceCycle != null
				&& cycle.performanceCycle.getStatus() != PerformanceCycleStatus.PLANNING_OPEN) {
			throw new IllegalStateException("Annual 360 assignments can only be prepared while the annual performance cycle is in Planning Open.");
		}
		if (!"DRAFT".equals(cycle.getStatus()) && !"NOMINATIONS".equals(cycle.getStatus())) {
			throw new IllegalStateException("Evaluator assignments can only be prepared while the cycle is in Draft or Nominations.");
		}
		List<FeedbackRequest> cycleRequests = new ArrayList<>(feedbackRequestRepository
				.findByContextTypeAndContextIdAndFeedbackType(cycle.contextType(), cycle.id(), "360"));
		List<Employee> eligibleEmployees = activeEmployees(employeeRepository.findAll()).stream()
				.filter(employee -> {
					String group = performanceGroup(employee);
					return "A".equals(group) || "B".equals(group);
				}).toList();
		if (eligibleEmployees.isEmpty()) {
			throw new IllegalStateException("No active employees are classified as eligible for annual 360 feedback.");
		}
		int created = 0;
		int alreadyAssigned = 0;
		int serial = 1;

		for (Employee subject : eligibleEmployees) {
			String group = performanceGroup(subject);
			List<FeedbackRequest> matchingRequests = cycleRequests.stream()
					.filter(candidate -> candidate.getEmployeeId().equals(subject.getId())).toList();
			if (matchingRequests.size() > 1) {
				throw new IllegalStateException("Multiple 360 requests already exist for " + subject.getEmployeeCode()
						+ " in cycle " + cycle.getCycleName() + ".");
			}
			FeedbackRequest request = matchingRequests.isEmpty() ? null : matchingRequests.get(0);
			if (request != null && feedbackRepository.existsByFeedbackRequestId(request.getId())) {
				alreadyAssigned++;
				continue;
			}
			if (request == null) {
				request = new FeedbackRequest();
				String requestCode;
				do {
					requestCode = "FB" + LocalDate.now(com.pms.system.util.DateUtil.APPLICATION_ZONE).format(DateTimeFormatter.BASIC_ISO_DATE)
							+ String.format(java.util.Locale.ROOT, "%03d", serial++);
				} while (feedbackRequestRepository.existsByRequestCode(requestCode));
				request.setRequestCode(requestCode);
				request.setEmployeeId(subject.getId());
				request.setContextType(cycle.contextType());
				request.setContextId(cycle.id());
				request.setFeedbackType("360");
				request.setStatus("NOMINATIONS");
				request.setCreatedBy(assignedBy);
				request.setDeadline(cycle.getSubmissionDeadline().atTime(23, 59, 59));
				request = feedbackRequestRepository.save(request);
				cycleRequests.add(request);
				if ("A".equals(group)) {
					saveCategorizedReviewers(request, groupAReviewers(subject));
				} else {
					saveCategorizedReviewers(request, List.of(new ReviewerPick(subject.getId(), "SELF")));
				}
			} else {
				request.setStatus("NOMINATIONS");
				feedbackRequestRepository.save(request);
				if ("A".equals(group)) {
					saveCategorizedReviewers(request, groupAReviewers(subject));
				} else {
					ensureSelfAssignment(request, subject);
				}
			}
			created++;
		}

		cycle.setStatus("NOMINATIONS", assignedBy);
		cycle.save();
		return "Annual 360 appraisee lists prepared for " + cycle.getCycleName() + ": " + created
				+ " created/refreshed, " + alreadyAssigned
				+ " with existing responses preserved. Review each Group B appraisee below and assign their evaluators before opening the cycle.";
	}

	@Override
	public void openAnnual360Assignment(Long requestId, String openedBy) {
		FeedbackRequest request = getAnnual360Request(requestId);
		if (!"NOMINATIONS".equalsIgnoreCase(request.getStatus())) {
			throw new IllegalStateException("This appraisee's assignment has already been opened or completed.");
		}
		Annual360CycleContext cycle = getAnnual360Cycle(request);
		if (!"NOMINATIONS".equalsIgnoreCase(cycle.getStatus())
				&& !"OPEN".equalsIgnoreCase(cycle.getStatus())) {
			throw new IllegalStateException("Review and prepare evaluator nominations before opening the assignment.");
		}
		validateCycleDates(cycle);
		if (!hasRequiredAssignments(request)) {
			throw incompleteAssignmentsException(List.of(request));
		}
		feedbackQuestionService.snapshotQuestionsForRequests(List.of(request));
		inviteAnnual360Reviewers(request, openedBy);
		cycle.setStatus("OPEN", openedBy);
		cycle.save();
	}

	@Override
	public void closeAnnual360Cycle(Long feedbackCycleId, String closedBy) {
		Annual360CycleContext cycle = getAnnual360Cycle(feedbackCycleId);
		if (!"OPEN".equals(cycle.getStatus())) {
			throw new IllegalStateException("Only an open feedback cycle can be closed.");
		}
		List<FeedbackRequest> cycleRequests = feedbackRequestRepository.findByContextTypeAndContextIdAndFeedbackType(
				cycle.contextType(), cycle.id(), "360");
		cycleRequests.stream()
				.filter(request -> "PENDING".equalsIgnoreCase(request.getStatus())
						|| "NOMINATIONS".equalsIgnoreCase(request.getStatus()))
				.forEach(request -> {
					request.setStatus("EXPIRED");
					request.setUpdatedBy(closedBy);
					feedbackRequestRepository.save(request);
				});
		cycle.setStatus("CLOSED", closedBy);
		cycle.save();
	}

	@Override
	public void approveAnnual360Results(Long feedbackCycleId, String approvedBy) {
		Annual360CycleContext cycle = getAnnual360Cycle(feedbackCycleId);
		if (!"CLOSED".equals(cycle.getStatus())) {
			throw new IllegalStateException("Close the feedback cycle before approving its results.");
		}
		cycle.setStatus("RESULTS_APPROVED", approvedBy);
		cycle.save();
	}

	@Override
	public void archiveAnnual360Cycle(Long feedbackCycleId, String archivedBy) {
		Annual360CycleContext cycle = getAnnual360Cycle(feedbackCycleId);
		if (!"RESULTS_APPROVED".equals(cycle.getStatus())) {
			throw new IllegalStateException("Approve cycle results before archiving the cycle.");
		}
		cycle.setStatus("ARCHIVED", archivedBy);
		cycle.save();
	}

	private List<ReviewerPick> groupAReviewers(Employee subject) {
		List<Employee> candidates = new ArrayList<>(getExecutiveRaterCandidates(subject));
		Collections.shuffle(candidates, reviewerRandom);
		List<ReviewerPick> result = new ArrayList<>();
		candidates.stream().limit(EXECUTIVE_EXTERNAL_RATER_COUNT)
				.map(employee -> new ReviewerPick(employee.getId(), "SUBORDINATE"))
				.forEach(result::add);
		result.add(new ReviewerPick(subject.getId(), "SELF"));
		return result;
	}

	@Override
	@Transactional(readOnly = true)
	public Feedback360NominationDTO getAnnual360Nominations(Long requestId) {
		FeedbackRequest request = getAnnual360Request(requestId);
		Feedback360NominationDTO nominations = new Feedback360NominationDTO();
		for (FeedbackRequestReviewer assignment : reviewerRepository.findByFeedbackRequestId(request.getId())) {
			switch (assignment.getReviewerType() == null ? "" : assignment.getReviewerType()) {
				case "PEER" -> nominations.getPeerIds().add(assignment.getReviewerId());
				case "SUBORDINATE" -> nominations.getSubordinateIds().add(assignment.getReviewerId());
				case "SUPERVISOR" -> nominations.getSupervisorIds().add(assignment.getReviewerId());
				case "SELF" -> {
				}
				default -> throw new IllegalStateException("The 360 assignment contains an unrecognized evaluator category.");
			}
		}
		return nominations;
	}

	@Override
	@Transactional(readOnly = true)
	public Feedback360NominationOptionsDTO getAnnual360NominationCandidates(Long requestId) {
		FeedbackRequest request = getAnnual360Request(requestId);
		Employee subject = employeeRepository.findById(request.getEmployeeId())
				.orElseThrow(() -> new IllegalStateException("The 360 appraisee no longer exists."));
		Feedback360NominationOptionsDTO options = new Feedback360NominationOptionsDTO();
		String group = performanceGroup(subject);
		options.setSubordinateOnly("A".equals(group));
		if ("A".equals(group)) {
			options.setSubordinates(getExecutiveRaterCandidates(subject));
			return options;
		}
		List<Employee> reportingLine = getSubordinateCandidates(subject);
		options.setSubordinates("B".equals(group)
				? getGroupBSubordinateCandidates(subject, reportingLine) : reportingLine);
		if (!options.isSubordinateOnly()) {
			options.setPeers(getPeerCandidates(subject, options.getSubordinates()));
			options.setSupervisors(getAdditionalRaterCandidates(subject, reportingLine.stream()
					.map(Employee::getId).collect(java.util.stream.Collectors.toSet())));
		}
		return options;
	}

	@Override
	public void updateAnnual360Nominations(Long requestId, Feedback360NominationDTO nominations) {
		FeedbackRequest request = getAnnual360Request(requestId);
		if (feedbackRepository.existsByFeedbackRequestId(requestId)) {
			throw new IllegalStateException("Evaluator nominations cannot be changed after any 360 response is received.");
		}
		Annual360CycleContext cycle = getAnnual360Cycle(request);
		if (!("NOMINATIONS".equalsIgnoreCase(cycle.getStatus())
				|| "OPEN".equalsIgnoreCase(cycle.getStatus()))
				|| !"NOMINATIONS".equalsIgnoreCase(request.getStatus())) {
			throw new IllegalStateException("Evaluator nominations can only be edited before the cycle is opened.");
		}
		Employee subject = employeeRepository.findById(request.getEmployeeId())
				.orElseThrow(() -> new IllegalStateException("The 360 appraisee no longer exists."));
		String group = performanceGroup(subject);
		if (!"A".equals(group) && !"B".equals(group)) {
			throw new IllegalStateException("Only Group A and Group B annual 360 assignments can be edited.");
		}
		List<Long> peers = uniqueIds(nominations.getPeerIds());
		List<Long> subordinates = uniqueIds(nominations.getSubordinateIds());
		List<Long> supervisors = uniqueIds(nominations.getSupervisorIds());
		if ("A".equals(group) && (!peers.isEmpty() || !supervisors.isEmpty())) {
			throw new IllegalArgumentException("Group A nominations must contain subordinate evaluators only.");
		}
		if (("A".equals(group) && subordinates.size() != EXECUTIVE_EXTERNAL_RATER_COUNT)
				|| (!"A".equals(group) && subordinates.size() != 3)
				|| peers.size() != ("A".equals(group) ? 0 : 3)
				|| supervisors.size() != ("A".equals(group) ? 0 : 3)) {
			throw new IllegalArgumentException("Select exactly " + ("A".equals(group)
					? "10 eligible active employees." : "3 peers, 3 subordinates, and 3 additional evaluators."));
		}
		Set<Long> selectedIds = new HashSet<>();
		for (Long id : peers) {
			if (!selectedIds.add(id)) {
				throw new IllegalArgumentException("An employee cannot be assigned to more than one evaluator category.");
			}
		}
		for (Long id : subordinates) {
			if (!selectedIds.add(id)) {
				throw new IllegalArgumentException("An employee cannot be assigned to more than one evaluator category.");
			}
		}
		for (Long id : supervisors) {
			if (!selectedIds.add(id)) {
				throw new IllegalArgumentException("An employee cannot be assigned to more than one evaluator category.");
			}
		}
		Feedback360NominationOptionsDTO eligible = getAnnual360NominationCandidates(requestId);
		validateEligibleIds(peers, eligible.getPeers(), "same-group peers");
		validateEligibleIds(subordinates, eligible.getSubordinates(),
				"A".equals(group) ? "active employees" : "relevant active subordinates");
		validateEligibleIds(supervisors, eligible.getSupervisors(), "additional active evaluators");
		if ("A".equals(group) && eligible.getSubordinates().size() < EXECUTIVE_EXTERNAL_RATER_COUNT) {
			throw new IllegalArgumentException("At least 10 eligible active employees must be available for this Group A appraisee.");
		}

		List<ReviewerPick> updated = new ArrayList<>();
		peers.forEach(id -> updated.add(new ReviewerPick(id, "PEER")));
		subordinates.forEach(id -> updated.add(new ReviewerPick(id, "SUBORDINATE")));
		supervisors.forEach(id -> updated.add(new ReviewerPick(id, "SUPERVISOR")));
		updated.add(new ReviewerPick(request.getEmployeeId(), "SELF"));
		saveCategorizedReviewers(request, updated);
	}

	private boolean hasRequiredAssignments(FeedbackRequest request) {
		Employee subject = employeeRepository.findById(request.getEmployeeId())
				.orElseThrow(() -> new IllegalStateException("An assigned appraisee no longer exists."));
		return hasRequiredAssignments(request, subject, performanceGroup(subject));
	}

	private IllegalStateException incompleteAssignmentsException(List<FeedbackRequest> requests) {
		List<String> incompleteAssignments = new ArrayList<>();
		for (FeedbackRequest request : requests) {
			Employee subject = employeeRepository.findById(request.getEmployeeId())
					.orElseThrow(() -> new IllegalStateException("An assigned appraisee no longer exists."));
			incompleteAssignments.add(describeIncompleteAssignments(request, subject, performanceGroup(subject)));
		}
		return new IllegalStateException("The appraisee must have the required evaluator mix before invitations are sent. "
				+ "Group A appraisees need exactly 10 selected active employees plus self; "
				+ "Group B appraisees need 3 peers, 3 subordinates, 3 additional evaluators, plus self. "
				+ "Review nominees for: " + String.join("; ", incompleteAssignments));
	}

	private void validateCycleDates(Annual360CycleContext cycle) {
		if (cycle.getStartDate().isAfter(java.time.LocalDate.now(com.pms.system.util.DateUtil.APPLICATION_ZONE))
				|| cycle.getSubmissionDeadline().isBefore(java.time.LocalDate.now(com.pms.system.util.DateUtil.APPLICATION_ZONE))) {
			throw new IllegalStateException("The cycle can only be opened on or after its start date and before its deadline.");
		}
		if (feedbackQuestionRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc().isEmpty()) {
			throw new IllegalStateException("Configure and activate questionnaire questions before opening the cycle.");
		}
	}

	private void inviteAnnual360Reviewers(FeedbackRequest request, String openedBy) {
		request.setStatus("PENDING");
		request.setUpdatedBy(openedBy);
		feedbackRequestRepository.save(request);
		List<FeedbackRequestReviewer> assignments = reviewerRepository.findByFeedbackRequestId(request.getId());
		assignments.forEach(assignment -> notifyReviewer(assignment.getReviewerId(),
				assignment.getReviewerType() == null ? "reviewer" : assignment.getReviewerType(), request));
	}

	private FeedbackRequest getAnnual360Request(Long requestId) {
		return feedbackRequestRepository.findById(requestId)
				.filter(request -> "360".equalsIgnoreCase(request.getFeedbackType())
						&& ("FEEDBACK_CYCLE".equalsIgnoreCase(request.getContextType())
								|| "PERFORMANCE_CYCLE".equalsIgnoreCase(request.getContextType())))
				.orElseThrow(() -> new IllegalArgumentException("Annual 360 assignment not found."));
	}

	private Annual360CycleContext getAnnual360Cycle(Long cycleId) {
		Optional<PerformanceCycle> performanceCycle = performanceCycleRepository.findById(cycleId);
		if (performanceCycle.isPresent()) {
			PerformanceCycle cycle = performanceCycle.get();
			if (cycle.getCycleType() != AppraisalCycleType.ANNUAL
					|| !Boolean.TRUE.equals(cycle.getActive())) {
				throw new IllegalArgumentException("Annual 360 feedback requires an active annual performance cycle.");
			}
			return new Annual360CycleContext(cycle);
		}
		return feedbackCycleRepository.findById(cycleId).map(Annual360CycleContext::new)
				.orElseThrow(() -> new IllegalArgumentException("Annual 360 performance cycle not found."));
	}

	private Annual360CycleContext getAnnual360Cycle(FeedbackRequest request) {
		if ("PERFORMANCE_CYCLE".equalsIgnoreCase(request.getContextType())) {
			return performanceCycleRepository.findById(request.getContextId())
					.filter(cycle -> cycle.getCycleType() == AppraisalCycleType.ANNUAL)
					.map(Annual360CycleContext::new)
					.orElseThrow(() -> new IllegalArgumentException("Annual 360 performance cycle not found."));
		}
		if ("FEEDBACK_CYCLE".equalsIgnoreCase(request.getContextType())) {
			return feedbackCycleRepository.findById(request.getContextId()).map(Annual360CycleContext::new)
					.orElseThrow(() -> new IllegalArgumentException("Annual 360 feedback cycle not found."));
		}
		throw new IllegalArgumentException("Annual 360 assignment is not linked to an annual cycle.");
	}

	private FeedbackCycleDTO toCycleDTO(PerformanceCycle cycle) {
		FeedbackCycleDTO dto = new FeedbackCycleDTO();
		dto.setId(cycle.getId());
		dto.setCycleName(cycle.getCycleName());
		dto.setCycleYear(cycle.getPerformanceYear());
		dto.setStartDate(cycle.getStartDate());
		dto.setSubmissionDeadline(cycle.getEndDate());
		dto.setStatus(cycle.getAnnual360Status() == null ? "DRAFT" : cycle.getAnnual360Status());
		dto.setPerformanceCycleStatus(cycle.getStatus().name());
		return dto;
	}

	private final class Annual360CycleContext {
		private final PerformanceCycle performanceCycle;
		private final FeedbackCycle feedbackCycle;

		private Annual360CycleContext(PerformanceCycle cycle) {
			this.performanceCycle = cycle;
			this.feedbackCycle = null;
		}

		private Annual360CycleContext(FeedbackCycle cycle) {
			this.performanceCycle = null;
			this.feedbackCycle = cycle;
		}

		private Long id() {
			return performanceCycle != null ? performanceCycle.getId() : feedbackCycle.getId();
		}

		private String contextType() {
			return performanceCycle != null ? "PERFORMANCE_CYCLE" : "FEEDBACK_CYCLE";
		}

		private String getCycleName() {
			return performanceCycle != null ? performanceCycle.getCycleName() : feedbackCycle.getCycleName();
		}

		private LocalDate getSubmissionDeadline() {
			return performanceCycle != null ? performanceCycle.getEndDate() : feedbackCycle.getSubmissionDeadline();
		}

		private LocalDate getStartDate() {
			return performanceCycle != null ? performanceCycle.getStartDate() : feedbackCycle.getStartDate();
		}

		private String getStatus() {
			if (performanceCycle == null) {
				return feedbackCycle.getStatus();
			}
			return performanceCycle.getAnnual360Status() == null ? "DRAFT" : performanceCycle.getAnnual360Status();
		}

		private void setStatus(String status, String updatedBy) {
			if (performanceCycle != null) {
				performanceCycle.setAnnual360Status(status);
				performanceCycle.setUpdatedBy(updatedBy);
			} else {
				feedbackCycle.setStatus(status);
				feedbackCycle.setUpdatedBy(updatedBy);
			}
		}

		private void save() {
			if (performanceCycle != null) {
				performanceCycleRepository.save(performanceCycle);
			} else {
				feedbackCycleRepository.save(feedbackCycle);
			}
		}
	}

	private List<Long> uniqueIds(List<Long> ids) {
		List<Long> cleanIds = ids == null ? List.of() : ids.stream().filter(Objects::nonNull).toList();
		if (cleanIds.size() != new HashSet<>(cleanIds).size()) {
			throw new IllegalArgumentException("An evaluator cannot be selected more than once in a category.");
		}
		return cleanIds;
	}

	private void validateEligibleIds(List<Long> selectedIds, List<Employee> eligible, String category) {
		Set<Long> eligibleIds = eligible.stream().map(Employee::getId).collect(java.util.stream.Collectors.toSet());
		if (!eligibleIds.containsAll(selectedIds)) {
			throw new IllegalArgumentException("Select only eligible " + category + ".");
		}
	}

	private List<Employee> activeEmployees(List<Employee> employees) {
		return employees.stream().filter(this::isActiveEmployee).toList();
	}

	private List<Employee> getExecutiveRaterCandidates(Employee subject) {
		return activeEmployees(employeeRepository.findAll()).stream()
				.filter(candidate -> !Objects.equals(candidate.getId(), subject.getId()))
				.toList();
	}

	private List<Employee> getSubordinateCandidates(Employee subject) {
		Set<Long> visited = new HashSet<>();
		visited.add(subject.getId());
		List<Employee> pending = new ArrayList<>(employeeRepository.findByManagerId(subject.getId()));
		List<Employee> subordinates = new ArrayList<>();
		for (int index = 0; index < pending.size(); index++) {
			Employee candidate = pending.get(index);
			if (candidate.getId() == null || !visited.add(candidate.getId())) {
				continue;
			}
			if (isActiveEmployee(candidate)) {
				subordinates.add(candidate);
			}
			pending.addAll(employeeRepository.findByManagerId(candidate.getId()));
		}
		return subordinates;
	}

	private boolean isActiveEmployee(Employee employee) {
		return employee.getEmploymentStatus() == null || employee.getEmploymentStatus() == EmploymentStatus.ACTIVE;
	}

	private List<Employee> getGroupBSubordinateCandidates(Employee subject, List<Employee> reportingLine) {
		java.util.LinkedHashMap<Long, Employee> candidates = new java.util.LinkedHashMap<>();
		reportingLine.forEach(employee -> candidates.put(employee.getId(), employee));
		activeEmployees(employeeRepository.findAll()).stream()
				.filter(employee -> !Objects.equals(employee.getId(), subject.getId()))
				.filter(employee -> "C".equals(performanceGroup(employee))
						|| "D".equals(performanceGroup(employee)))
				.forEach(employee -> candidates.putIfAbsent(employee.getId(), employee));
		return List.copyOf(candidates.values());
	}

	private List<Employee> getPeerCandidates(Employee subject, List<Employee> subordinates) {
		String subjectGroup = performanceGroup(subject);
		if (subjectGroup.isEmpty()) {
			throw new IllegalStateException("Set the appraisee performance group before assigning same-group peers.");
		}
		Set<Long> subordinateIds = subordinates.stream().map(Employee::getId)
				.collect(java.util.stream.Collectors.toSet());
		return activeEmployees(employeeRepository.findAll()).stream()
				.filter(candidate -> subjectGroup.equals(performanceGroup(candidate)))
				.filter(candidate -> !Objects.equals(candidate.getId(), subject.getId()))
				.filter(candidate -> !subordinateIds.contains(candidate.getId()))
				.filter(candidate -> !isExecutive(candidate))
				.toList();
	}

	private List<Employee> getAdditionalRaterCandidates(Employee subject, Set<Long> excludedIds) {
		return activeEmployees(employeeRepository.findAll()).stream()
				.filter(candidate -> !Objects.equals(candidate.getId(), subject.getId()))
				.filter(candidate -> !excludedIds.contains(candidate.getId()))
				.toList();
	}

	private boolean isExecutive(Employee employee) {
		String designation = ((employee.getDesignationCode() == null ? ""
				: employee.getDesignationCode()) + " "
				+ (employee.getPositionJobTitle() == null ? "" : employee.getPositionJobTitle()))
				.toUpperCase(java.util.Locale.ROOT);
		return designation.contains("CEO") || designation.contains("DIRECTOR");
	}

	private boolean hasRequiredAssignments(FeedbackRequest request, Employee subject, String group) {
		List<FeedbackRequestReviewer> assignments = reviewerRepository.findByFeedbackRequestId(request.getId());
		boolean hasSelfAssignment = assignments.stream().anyMatch(assignment ->
				"SELF".equalsIgnoreCase(assignment.getReviewerType())
						&& Objects.equals(assignment.getReviewerId(), subject.getId()));
		if ("A".equals(group)) {
			Set<Long> assignedSubordinates = assignments.stream()
					.filter(assignment -> "SUBORDINATE".equalsIgnoreCase(assignment.getReviewerType()))
					.map(FeedbackRequestReviewer::getReviewerId).collect(java.util.stream.Collectors.toSet());
			Set<Long> eligibleSubordinates = getExecutiveRaterCandidates(subject).stream()
					.map(Employee::getId).collect(java.util.stream.Collectors.toSet());
			return eligibleSubordinates.size() >= EXECUTIVE_EXTERNAL_RATER_COUNT
					&& assignedSubordinates.size() == EXECUTIVE_EXTERNAL_RATER_COUNT
					&& eligibleSubordinates.containsAll(assignedSubordinates)
					&& hasSelfAssignment && assignments.size() == EXECUTIVE_EXTERNAL_RATER_COUNT + 1;
		}
		return reviewerRepository.countByFeedbackRequestIdAndReviewerType(request.getId(), "PEER") == 3
				&& reviewerRepository.countByFeedbackRequestIdAndReviewerType(request.getId(), "SUBORDINATE") == 3
				&& reviewerRepository.countByFeedbackRequestIdAndReviewerType(request.getId(), "SUPERVISOR") == 3
				&& hasSelfAssignment && assignments.size() == 10;
	}

	private String describeIncompleteAssignments(FeedbackRequest request, Employee subject, String group) {
		List<FeedbackRequestReviewer> assignments = reviewerRepository.findByFeedbackRequestId(request.getId());
		long peers = countAssignments(assignments, "PEER");
		long subordinates = countAssignments(assignments, "SUBORDINATE");
		long additionalRaters = countAssignments(assignments, "SUPERVISOR");
		long selfAssessments = countAssignments(assignments, "SELF");
		String appraisee = subject.getEmployeeCode() == null || subject.getEmployeeCode().isBlank()
				? "appraisee " + subject.getId() : subject.getEmployeeCode();
		if ("A".equals(group)) {
			return appraisee + " (Group A): " + subordinates + "/10 selected active external raters and "
					+ (selfAssessments == 1 ? "self-assessment assigned" : "self-assessment missing");
		}
		return appraisee + " (Group B): peers " + peers + "/3, subordinates " + subordinates
				+ "/3, additional raters " + additionalRaters + "/3, self-assessment "
				+ (selfAssessments == 1 ? "assigned" : "missing");
	}

	private long countAssignments(List<FeedbackRequestReviewer> assignments, String reviewerType) {
		return assignments.stream()
				.filter(assignment -> reviewerType.equalsIgnoreCase(assignment.getReviewerType()))
				.count();
	}

	private String performanceGroup(Employee employee) {
		return PerformanceGroup.from(employee.getEmployeeGroup())
				.map(PerformanceGroup::name)
				.orElseGet(() -> designationGroupingRepository
						.findByDesignationCodeAndActiveTrue(employee.getDesignationCode())
						.flatMap(grouping -> PerformanceGroup.from(grouping.getEmployeeGroup()))
						.map(PerformanceGroup::name)
						.orElse(""));
	}

	private void saveCategorizedReviewers(FeedbackRequest request, List<ReviewerPick> reviewers) {
		reviewerRepository.deleteByFeedbackRequestId(request.getId());
		for (ReviewerPick reviewer : reviewers) {
			saveReviewer(request, reviewer);
		}
	}

	private void ensureSelfAssignment(FeedbackRequest request, Employee subject) {
		List<FeedbackRequestReviewer> assignments = reviewerRepository.findByFeedbackRequestId(request.getId());
		boolean hasSelfAssignment = assignments.stream().anyMatch(assignment ->
				"SELF".equalsIgnoreCase(assignment.getReviewerType())
						&& Objects.equals(assignment.getReviewerId(), subject.getId()));
		if (hasSelfAssignment) {
			return;
		}
		boolean appraiseeAlreadyAssignedInAnotherRole = assignments.stream()
				.anyMatch(assignment -> Objects.equals(assignment.getReviewerId(), subject.getId()));
		if (appraiseeAlreadyAssignedInAnotherRole) {
			saveCategorizedReviewers(request, List.of(new ReviewerPick(subject.getId(), "SELF")));
			return;
		}
		saveReviewer(request, new ReviewerPick(subject.getId(), "SELF"));
	}

	private void saveReviewer(FeedbackRequest request, ReviewerPick reviewer) {
		FeedbackRequestReviewer assignment = new FeedbackRequestReviewer();
		assignment.setFeedbackRequest(request);
		assignment.setReviewerId(reviewer.employeeId());
		assignment.setReviewerType(reviewer.role());
		reviewerRepository.save(assignment);
	}

	private void saveReviewers(FeedbackRequest request, List<Long> reviewerIds) {
		reviewerRepository.deleteByFeedbackRequestId(request.getId());
		for (Long reviewerId : reviewerIds) {
			saveReviewer(request, new ReviewerPick(reviewerId, null));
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
		employeeRepository.findById(request.getEmployeeId())
				.ifPresent(employee -> dto.setEmployeeName(employee.getEmployeeName()));
		List<FeedbackRequestReviewer> assignments = reviewerRepository.findByFeedbackRequestId(request.getId());
		dto.setReviewerIds(assignments.stream().filter(assignment -> !"SELF".equalsIgnoreCase(assignment.getReviewerType()))
				.map(FeedbackRequestReviewer::getReviewerId).toList());
		dto.setAssignedReviewerCount((int) assignments.stream()
				.filter(assignment -> !"SELF".equalsIgnoreCase(assignment.getReviewerType())).count());
		dto.setResponsesReceived((int) feedbackRepository.findByFeedbackRequestId(request.getId()).stream()
				.filter(feedback -> !Objects.equals(feedback.getReviewerId(), request.getEmployeeId()))
				.map(com.pms.system.pms.entity.Feedback::getReviewerId).filter(Objects::nonNull).distinct().count());
		boolean selfSubmitted = feedbackRepository.existsByFeedbackRequestIdAndReviewerId(request.getId(),
				request.getEmployeeId());
		dto.setSelfAssessmentSubmitted(selfSubmitted);
		boolean hasSubmittedResponses = dto.getResponsesReceived() > 0 || selfSubmitted;
		dto.setCompletionStatus("COMPLETED".equalsIgnoreCase(request.getStatus()) ? "COMPLETED"
				: request.getDeadline() != null && request.getDeadline().isBefore(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE)) ? "OVERDUE"
						: hasSubmittedResponses ? "IN_PROGRESS"
								: "PENDING".equalsIgnoreCase(request.getStatus()) ? "PENDING" : "NOT_STARTED");
		dto.setReviewerMixSummary(assignments.stream().map(FeedbackRequestReviewer::getReviewerType)
				.filter(Objects::nonNull)
				.filter(type -> !"SELF".equalsIgnoreCase(type))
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
		String appraiseeName = employeeRepository.findById(request.getEmployeeId())
				.map(Employee::getEmployeeName).orElse("the assigned appraisee");
		notification.setMessage("You have been selected as a " + reviewerRole.toLowerCase()
				+ " to provide " + request.getFeedbackType() + " feedback for " + appraiseeName
				+ ". Feedback code: " + request.getRequestCode()
				+ ". Deadline: " + (request.getDeadline() == null ? "not specified" : request.getDeadline()) + ".");
		notification.setLink("/feedback/my");
		notification.setPriority("HIGH");
		notificationService.createNotification(notification);
	}

	private void notifyReviewer(Long reviewerId, FeedbackRequest request) {
		notifyReviewer(reviewerId, "reviewer", request);
	}
}
