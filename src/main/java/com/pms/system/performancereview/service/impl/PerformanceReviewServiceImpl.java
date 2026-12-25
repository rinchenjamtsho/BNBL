package com.pms.system.performancereview.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.enums.ReviewStatus;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.audit.service.AuditLogService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.performancereview.service.Appraisal360ScoringService;
import com.pms.system.performancereview.service.PerformanceReviewService;
import com.pms.system.performancereview.service.PerformanceReviewSupervisorResolver;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.dto.PerformanceReviewDTO;
import com.pms.system.pms.dto.RatingDistributionDTO;
import com.pms.system.pms.dto.RatingConvergenceHistoryDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.FeedbackCycle;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.entity.RatingConvergenceHistory;
import com.pms.system.pms.mapper.PerformanceReviewMapper;
import com.pms.system.pms.repository.FeedbackCycleRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.user.repository.UserRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;
import com.pms.system.pms.repository.RatingConvergenceHistoryRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceReviewServiceImpl implements PerformanceReviewService {

	private final PerformanceReviewRepository performanceReviewRepository;
	private final RatingConvergenceHistoryRepository ratingConvergenceHistoryRepository;
	private final PerformancePlanRepository performancePlanRepository;
	private final PerformanceReviewMapper performanceReviewMapper;
	private final EmployeeRepository employeeRepository;
	private final NotificationService notificationService;
	private final AuditLogService auditLogService;
	private final UserRepository userRepository;
	private final FeedbackRequestRepository feedbackRequestRepository;
	private final FeedbackCycleRepository feedbackCycleRepository;
	private final PerformanceCycleRepository performanceCycleRepository;
	private final Appraisal360ScoringService appraisal360ScoringService;
	private final PerformanceReviewSupervisorResolver supervisorResolver;

	@Override
	public PerformanceReviewDTO createPerformanceReview(PerformanceReviewDTO dto) {
		log.info("Creating performance review");
		if (dto.getPerformancePlanId() != null && dto.getReviewType() != null
				&& performanceReviewRepository
						.findByPerformancePlanIdAndReviewType(dto.getPerformancePlanId(), dto.getReviewType())
						.isPresent()) {
			throw new IllegalArgumentException("A review of this type already exists for the selected performance plan.");
		}

		PerformanceReview review = performanceReviewMapper.toEntity(dto);

		if (dto.getPerformancePlanId() != null) {
			performancePlanRepository.findById(dto.getPerformancePlanId()).ifPresentOrElse(
					plan -> review.setPerformancePlanId(plan.getId()),
					() -> log.warn("Performance plan not found with ID: {}, proceeding without plan assignment", dto.getPerformancePlanId())
			);
		}

		if (review.getStatus() == null) {
			review.setStatus(ReviewStatus.DRAFT);
		}
		if (review.getContractPositionReview() == null) {
			review.setContractPositionReview(false);
		}
		validateContractReviewAssignments(review);
		PerformanceReview savedReview = performanceReviewRepository.save(review);
		log.info("Performance review created successfully. ID: {}", savedReview.getId());

		return performanceReviewMapper.toDTO(savedReview);
	}

	@Override
	public PerformanceReviewDTO updatePerformanceReview(Long id, PerformanceReviewDTO dto) {
		log.info("Updating performance review ID: {}", id);

		PerformanceReview review = performanceReviewRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance review not found with ID: " + id));
		if (review.getStatus() != ReviewStatus.DRAFT) {
			throw new IllegalStateException("Review details are locked after the self-assessment stage begins.");
		}

		if (dto.getPerformancePlanId() != null) {
			performancePlanRepository.findById(dto.getPerformancePlanId()).ifPresentOrElse(
					plan -> review.setPerformancePlanId(plan.getId()),
					() -> log.warn("Performance plan not found with ID: {}, proceeding without plan assignment", dto.getPerformancePlanId())
			);
		}

		performanceReviewMapper.updateEntity(dto, review);
		validateContractReviewAssignments(review);
		PerformanceReview updatedReview = performanceReviewRepository.save(review);
		log.info("Performance review updated successfully. ID: {}", updatedReview.getId());

		return performanceReviewMapper.toDTO(updatedReview);
	}

	@Override
	@Transactional(readOnly = true)
	public PerformanceReviewDTO getPerformanceReviewById(Long id) {
		PerformanceReview review = performanceReviewRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance review not found with ID: " + id));
		return toDTOWithReleaseGate(review);
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceReviewDTO> getAllPerformanceReviews() {
		return performanceReviewRepository.findAll().stream().map(this::toDTOWithReleaseGate).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceReviewDTO> getActivePerformanceReviews() {
		return performanceReviewRepository.findAll().stream().map(this::toDTOWithReleaseGate).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceReviewDTO> getByPerformancePlanId(Long performancePlanId) {
		return performanceReviewRepository.findByPerformancePlanIdOrderByCreatedAtDesc(performancePlanId).stream()
				.map(this::toDTOWithReleaseGate).toList();
	}

	@Override
	public void submitSelfAssessment(Long id, Long employeeId, Double rating, String comments, String username) {
		PerformanceReview review = getReview(id);
		Employee employee = getSubjectEmployee(review);
		if (!employee.getId().equals(employeeId)) {
			throw new IllegalStateException("Only the employee being reviewed can submit a self-assessment.");
		}
		if (review.getStatus() != ReviewStatus.DRAFT) {
			throw new IllegalStateException("Self-assessment can only be submitted while the review is in draft.");
		}
		validateRating(rating);
		review.setSelfRating(BigDecimal.valueOf(rating));
		review.setEmployeeComments(comments);
		ReviewStatus nextStatus = Boolean.TRUE.equals(review.getContractPositionReview())
				? ReviewStatus.OSM_REVIEW_PENDING : ReviewStatus.SELF_ASSESSMENT_COMPLETED;
		review.setStatus(nextStatus);
		performanceReviewRepository.save(review);
		recordReviewTransition(review, username, ReviewStatus.DRAFT.name(), nextStatus.name());
	}

	@Override
	public void submitOsmReview(Long id, Long reviewerId, String comments, String username) {
		PerformanceReview review = getReview(id);
		requireAssignedReviewer(review.getOsmReviewerId(), reviewerId, "OSM");
		if (review.getStatus() != ReviewStatus.OSM_REVIEW_PENDING) {
			throw new IllegalStateException("OSM review can only follow the employee's self-assessment.");
		}
		review.setOsmComments(comments);
		review.setStatus(ReviewStatus.HR_CHIEF_REVIEW_PENDING);
		performanceReviewRepository.save(review);
		recordReviewTransition(review, username, ReviewStatus.OSM_REVIEW_PENDING.name(),
				ReviewStatus.HR_CHIEF_REVIEW_PENDING.name());
	}

	@Override
	public void submitHrChiefReview(Long id, Long reviewerId, String comments, String username) {
		PerformanceReview review = getReview(id);
		requireAssignedReviewer(review.getHrChiefReviewerId(), reviewerId, "HR Chief");
		if (review.getStatus() != ReviewStatus.HR_CHIEF_REVIEW_PENDING) {
			throw new IllegalStateException("HR Chief review can only follow OSM review.");
		}
		review.setHrChiefComments(comments);
		review.setStatus(ReviewStatus.SUPERVISOR_REVIEW_PENDING);
		performanceReviewRepository.save(review);
		recordReviewTransition(review, username, ReviewStatus.HR_CHIEF_REVIEW_PENDING.name(),
				ReviewStatus.SUPERVISOR_REVIEW_PENDING.name());
	}

	@Override
	public void submitSupervisorAssessment(Long id, Long supervisorId, Double rating, Double corporateScore,
			String comments, String username) {
		PerformanceReview review = getReview(id);
		Employee employee = getSubjectEmployee(review);
		if (!isAssignedSupervisor(review, employee, supervisorId)) {
			throw new IllegalStateException("Only the assigned supervisor can complete this assessment.");
		}
		ReviewStatus requiredStatus = Boolean.TRUE.equals(review.getContractPositionReview())
				? ReviewStatus.SUPERVISOR_REVIEW_PENDING : ReviewStatus.SELF_ASSESSMENT_COMPLETED;
		if (review.getStatus() != requiredStatus) {
			throw new IllegalStateException("Supervisor assessment can only follow a completed self-assessment.");
		}
		BigDecimal supervisorRating;
		if (Boolean.TRUE.equals(review.getContractPositionReview())) {
			validateRating(corporateScore);
			review.setCorporateScore(BigDecimal.valueOf(corporateScore));
			supervisorRating = BigDecimal.valueOf(corporateScore);
		} else {
			validateRating(rating);
			review.setManagerRating(BigDecimal.valueOf(rating));
			supervisorRating = BigDecimal.valueOf(rating);
		}
		String feedback360Category = get360Category(employee);
		if (feedback360Category != null) {
			PerformancePlan plan = performancePlanRepository.findById(review.getPerformancePlanId())
					.orElseThrow(() -> new IllegalStateException("The appraisal performance plan no longer exists."));
			PerformanceCycle cycle = performanceCycleRepository.findById(plan.getPerformanceCycleId())
					.orElseThrow(() -> new IllegalStateException("The appraisal performance cycle no longer exists."));
			Appraisal360ScoringService.ScoringResult scoring = appraisal360ScoringService.includeApproved360Score(
					employee.getId(), cycle.getPerformanceYear(), feedback360Category, supervisorRating);
			review.setFeedback360Score(scoring.feedback360Rating());
			review.setFeedback360WeightPercent(scoring.feedback360WeightPercent());
			supervisorRating = scoring.combinedRating();
			review.setFinalScore(supervisorRating);
		}
		review.setConvergedRating(supervisorRating);
		review.setManagerComments(comments);
		ReviewStatus nextStatus = ReviewStatus.MANAGER_ASSESSMENT_COMPLETED;
		review.setStatus(nextStatus);
		PerformanceReview savedReview = performanceReviewRepository.save(review);
		recordRatingAmendment(savedReview, supervisorId, username, null, supervisorRating,
				comments == null || comments.isBlank() ? "Initial supervisor rating submitted." : comments.trim());
		recordReviewTransition(review, username, requiredStatus.name(),
				nextStatus.name());
	}

	@Override
	public void signOffByEmployee(Long id, Long employeeId, String username) {
		PerformanceReview review = getReview(id);
		Employee employee = getSubjectEmployee(review);
		if (!employee.getId().equals(employeeId)) {
			throw new IllegalStateException("Only the employee being reviewed can sign off as employee.");
		}
		if ((review.getStatus() != ReviewStatus.MANAGER_ASSESSMENT_COMPLETED
				&& review.getStatus() != ReviewStatus.FEEDBACK_360_PENDING)
				|| !hasManualAppraiserRating(review)) {
			throw new IllegalStateException("The employee and appraiser assessments must be complete before final sign-off.");
		}
		review.setStatus(ReviewStatus.MANAGER_ASSESSMENT_COMPLETED);
		if (review.getEmployeeSignedOffAt() == null) {
			review.setEmployeeSignedOffAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
			review.setEmployeeSignedOffBy(username);
			performanceReviewRepository.save(review);
			recordReviewTransition(review, username, "AWAITING_EMPLOYEE_SIGN_OFF", "EMPLOYEE_SIGNED_OFF");
		}
	}

	@Override
	public void signOffBySupervisor(Long id, Long supervisorId, String username) {
		PerformanceReview review = getReview(id);
		Employee employee = getSubjectEmployee(review);
		if (!isAssignedSupervisor(review, employee, supervisorId)) {
			throw new IllegalStateException("Only the assigned supervisor can sign off this review.");
		}
		if (review.getEmployeeSignedOffAt() == null) {
			throw new IllegalStateException("Employee sign-off is required before supervisor countersignature.");
		}
		if ((review.getStatus() != ReviewStatus.MANAGER_ASSESSMENT_COMPLETED
				&& review.getStatus() != ReviewStatus.FEEDBACK_360_PENDING)
				|| !hasManualAppraiserRating(review)) {
			throw new IllegalStateException("The employee and appraiser assessments must be complete before final sign-off.");
		}
		review.setStatus(ReviewStatus.MANAGER_ASSESSMENT_COMPLETED);
		if (review.getSupervisorSignedOffAt() == null) {
			review.setSupervisorSignedOffAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
			review.setSupervisorSignedOffBy(username);
			review.setReviewedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
			review.setReviewedBy(username);
			performanceReviewRepository.save(review);
			recordReviewTransition(review, username, "AWAITING_SUPERVISOR_SIGN_OFF", "SUPERVISOR_SIGNED_OFF");
		}
	}

	@Override
	public boolean canConvergeRating(Long id, Long reviewerId, String username) {
		PerformanceReview review = getReview(id);
		Employee employee = getSubjectEmployee(review);
		return review.getStatus() == ReviewStatus.MANAGER_ASSESSMENT_COMPLETED
				&& review.getEmployeeSignedOffAt() != null
				&& review.getSupervisorSignedOffAt() != null
				&& getCurrentConvergenceRating(review) != null
				&& review.getFinalRatingReleasedAt() == null
				&& review.getConvergenceFinalizedAt() == null
				&& isAuthorizedConvergenceReviewer(review, employee, reviewerId, username)
				&& hasRequired360Completion(review, employee);
	}

	@Override
	public void convergeRating(Long id, Long reviewerId, Double rating, String remarks, String username) {
		if (rating == null || !Double.isFinite(rating) || rating < 1 || rating > 5
				|| BigDecimal.valueOf(rating).stripTrailingZeros().scale() > 2) {
			throw new IllegalArgumentException("Convergence ratings must be between 1 and 5 with at most two decimals.");
		}
		if (remarks == null || remarks.isBlank()) {
			throw new IllegalArgumentException("Remarks are required for every convergence review.");
		}
		String normalizedRemarks = remarks.trim();
		if (normalizedRemarks.length() > 1000) {
			throw new IllegalArgumentException("Convergence remarks cannot exceed 1000 characters.");
		}
		PerformanceReview review = getReview(id);
		if (!canConvergeRating(id, reviewerId, username)) {
			throw new IllegalStateException(
					"Only the next authorized reviewer in the convergence order can review this rating.");
		}
		BigDecimal previousRating = getCurrentConvergenceRating(review);
		BigDecimal submittedRating = BigDecimal.valueOf(rating).setScale(2, java.math.RoundingMode.HALF_UP);
		boolean finalReviewer = isChiefExecutive(reviewerId, username);
		BigDecimal appliedRating = finalReviewer
				? submittedRating.setScale(0, java.math.RoundingMode.HALF_UP)
				: submittedRating;
		review.setConvergedRating(appliedRating);
		if (finalReviewer) {
			review.setConvergenceFinalizedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
			review.setConvergenceFinalizedBy(username);
		}
		performanceReviewRepository.save(review);
		recordRatingAmendment(review, reviewerId, username, previousRating, submittedRating, normalizedRemarks);
		recordReviewTransition(review, username, previousRating.toPlainString(), appliedRating.toPlainString());
	}

	@Override
	@Transactional(readOnly = true)
	public List<RatingConvergenceHistoryDTO> getRatingConvergenceHistory(Long id) {
		getReview(id);
		return ratingConvergenceHistoryRepository.findByPerformanceReviewIdOrderByCreatedAtAscIdAsc(id).stream()
				.map(history -> new RatingConvergenceHistoryDTO(
						history.getPreviousRating() == null ? null : history.getPreviousRating().doubleValue(),
						history.getNewRating().doubleValue(),
						history.getActorUsername(),
						history.getActorDesignation(),
						history.getRemarks(),
						history.getCreatedAt()))
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<RatingDistributionDTO> getReleasedRatingDistribution(Long performanceCycleId) {
		long[] counts = new long[6];
		List<PerformanceReview> releasedReviews = performanceCycleId == null
				? performanceReviewRepository.findByFinalRatingReleasedAtIsNotNull()
				: performanceReviewRepository.findReleasedByPerformanceCycleId(performanceCycleId);
		for (PerformanceReview review : releasedReviews) {
			if (review.getConvergedRating() == null) {
				log.warn("Released appraisal {} has no final rating and is omitted from the distribution.", review.getId());
				continue;
			}
			try {
				int rating = review.getConvergedRating().intValueExact();
				if (rating < 1 || rating > 5) {
					log.warn("Released appraisal {} has an out-of-range final rating and is omitted from the distribution.",
							review.getId());
					continue;
				}
				counts[rating]++;
			} catch (ArithmeticException e) {
				log.warn("Released appraisal {} has a non-integer final rating and is omitted from the distribution.",
						review.getId());
			}
		}
		long total = 0;
		for (int rating = 1; rating <= 5; rating++) {
			total += counts[rating];
		}
		long releasedRatingCount = total;
		List<RatingDistributionDTO> distribution = new ArrayList<>(5);
		for (int rating = 1; rating <= 5; rating++) {
			long count = counts[rating];
			double percentage = releasedRatingCount == 0 ? 0.0
					: Math.round(count * 1000.0 / releasedRatingCount) / 10.0;
			distribution.add(new RatingDistributionDTO(rating, count, percentage));
		}
		return List.copyOf(distribution);
	}

	@Override
	public void releaseFinalRating(Long id, String username) {
		if (!isRatingReleaseAdministrator(username)) {
			throw new IllegalStateException("Only an HR administrator can release final performance ratings.");
		}
		PerformanceReview review = getReview(id);
		Employee employee = getSubjectEmployee(review);
		if (review.getEmployeeSignedOffAt() == null || review.getSupervisorSignedOffAt() == null) {
			throw new IllegalStateException("Both employee and supervisor sign-offs are required before rating release.");
		}
		if (review.getStatus() != ReviewStatus.MANAGER_ASSESSMENT_COMPLETED) {
			throw new IllegalStateException("The appraisal must be complete before HR can release its final rating.");
		}
		if (!hasRequired360Completion(review, employee)) {
			throw new IllegalStateException("Required 360 feedback must be completed and approved before rating release.");
		}
		if (review.getConvergenceFinalizedAt() == null || review.getConvergedRating() == null) {
			throw new IllegalStateException("CEO convergence review is required before HR can release the final rating.");
		}
		if (!isValidConvergedRating(review.getConvergedRating())) {
			throw new IllegalStateException("The converged rating must be a whole number from 1 to 5 before release.");
		}
		if (review.getFinalRatingReleasedAt() == null) {
			review.setFinalRatingReleasedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
			review.setFinalRatingReleasedBy(username);
			review.setStatus(ReviewStatus.COMPLETED);
			performanceReviewRepository.save(review);
			recordRatingRelease(review, username);
			sendRatingReleaseNotification(review, employee.getId());
		}
	}

	private boolean isValidConvergedRating(BigDecimal rating) {
		if (rating == null) {
			return false;
		}
		try {
			int value = rating.intValueExact();
			return value >= 1 && value <= 5;
		} catch (ArithmeticException e) {
			return false;
		}
	}

	@Override
	public void deletePerformanceReview(Long id) {
		log.info("Deleting performance review ID: {}", id);
		PerformanceReview review = performanceReviewRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance review not found with ID: " + id));
		if (review.getStatus() != ReviewStatus.DRAFT || review.getFinalRatingReleasedAt() != null) {
			throw new IllegalStateException("Submitted or released appraisal records are retained as history and cannot be deleted.");
		}
		performanceReviewRepository.delete(review);
		log.info("Performance review deleted successfully. ID: {}", id);
	}

	@Override
	public void deactivatePerformanceReview(Long id) {
		PerformanceReview review = performanceReviewRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance review not found with ID: " + id));
		review.setStatus(ReviewStatus.COMPLETED);
		performanceReviewRepository.save(review);
		log.info("Performance review deactivated successfully. ID: {}", id);
	}

	private PerformanceReview getReview(Long id) {
		return performanceReviewRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance review not found with ID: " + id));
	}

	private Employee getSubjectEmployee(PerformanceReview review) {
		var plan = performancePlanRepository.findById(review.getPerformancePlanId())
				.orElseThrow(() -> new IllegalStateException("Performance plan not found for this review."));
		return employeeRepository.findById(plan.getEmployeeId())
				.orElseThrow(() -> new IllegalStateException("Employee not found for this review."));
	}

	private boolean hasManualAppraiserRating(PerformanceReview review) {
		return Boolean.TRUE.equals(review.getContractPositionReview())
				? review.getCorporateScore() != null : review.getManagerRating() != null;
	}

	private void validateRating(Double rating) {
		if (rating == null || !Double.isFinite(rating) || rating < 1 || rating > 5) {
			throw new IllegalArgumentException("Ratings must be between 1 (highest) and 5 (lowest).");
		}
	}

	private void validateContractReviewAssignments(PerformanceReview review) {
		if (!Boolean.TRUE.equals(review.getContractPositionReview())) {
			return;
		}
		requireExistingEmployee(review.getOsmReviewerId(), "OSM reviewer");
		requireExistingEmployee(review.getHrChiefReviewerId(), "HR Chief reviewer");
		requireExistingEmployee(review.getFinalSupervisorId(), "final supervisor");
	}

	private void requireExistingEmployee(Long employeeId, String label) {
		if (employeeId == null || !employeeRepository.existsById(employeeId)) {
			throw new IllegalArgumentException("Select a valid " + label + " for this contract-position review.");
		}
	}

	private void requireAssignedReviewer(Long assignedId, Long actorId, String label) {
		if (assignedId == null || !assignedId.equals(actorId)) {
			throw new IllegalStateException("Only the assigned " + label + " can perform this review stage.");
		}
	}

	private boolean isAssignedSupervisor(PerformanceReview review, Employee employee, Long actorId) {
		Long assignedId = getAssignedSupervisorId(review, employee);
		return assignedId != null && assignedId.equals(actorId);
	}

	private Long getAssignedSupervisorId(PerformanceReview review, Employee employee) {
		if (Boolean.TRUE.equals(review.getContractPositionReview())) {
			return review.getFinalSupervisorId();
		}
		Long transferSupervisorId = supervisorResolver.resolveTransferSupervisor(review, employee);
		if (transferSupervisorId != null) {
			return transferSupervisorId;
		}
		if (review.getFinalSupervisorId() != null) {
			return review.getFinalSupervisorId();
		}
		return employee.getManager() == null ? null : employee.getManager().getId();
	}

	private boolean isAuthorizedConvergenceReviewer(PerformanceReview review, Employee employee, Long reviewerId,
			String username) {
		if (reviewerId == null) {
			return false;
		}
		boolean chiefExecutive = isChiefExecutive(reviewerId, username);
		Set<Long> completedReviewers = ratingConvergenceHistoryRepository
				.findByPerformanceReviewIdOrderByCreatedAtAscIdAsc(review.getId()).stream()
				.map(RatingConvergenceHistory::getActorEmployeeId)
				.collect(java.util.stream.Collectors.toSet());
		if (isBranchEmployee(employee)) {
			List<Long> requiredReviewers = getBranchConvergenceStageReviewerIds(review, employee);
			if (requiredReviewers.size() < 2) {
				return false;
			}
			if (chiefExecutive) {
				return requiredReviewers.stream().allMatch(completedReviewers::contains);
			}
			return requiredReviewers.stream()
					.filter(stageReviewerId -> !completedReviewers.contains(stageReviewerId))
					.findFirst()
					.map(stageReviewerId -> stageReviewerId.equals(reviewerId))
					.orElse(false);
		}
		List<Long> requiredReviewers = getNonBranchConvergenceStageReviewerIds(review, employee);
		if (chiefExecutive) {
			return requiredReviewers.stream()
					.filter(stageReviewerId -> !stageReviewerId.equals(reviewerId))
					.allMatch(completedReviewers::contains);
		}
		return requiredReviewers.stream()
				.filter(stageReviewerId -> !completedReviewers.contains(stageReviewerId))
				.findFirst()
				.map(stageReviewerId -> stageReviewerId.equals(reviewerId))
				.orElse(false);
	}

	private List<Long> getNonBranchConvergenceStageReviewerIds(PerformanceReview review, Employee employee) {
		Long assignedSupervisorId = getAssignedSupervisorId(review, employee);
		if (assignedSupervisorId == null) {
			return List.of();
		}
		Employee manager = employeeRepository.findById(assignedSupervisorId)
				.map(Employee::getManager)
				.orElse(null);
		List<Long> reviewerIds = new ArrayList<>();
		Set<Long> visited = new HashSet<>();
		while (manager != null && manager.getId() != null && visited.add(manager.getId())) {
			if (!isChiefExecutiveTitle(manager)) {
				reviewerIds.add(manager.getId());
			}
			manager = manager.getManager();
		}
		return List.copyOf(reviewerIds);
	}

	private boolean isChiefExecutiveTitle(Employee employee) {
		String title = getEmployeeTitle(employee);
		return title.contains("ceo") || title.contains("chief executive");
	}

	private boolean hasRequired360Completion(PerformanceReview review, Employee employee) {
		if (!requiresAnnual360(employee)) {
			return true;
		}
		PerformancePlan plan = performancePlanRepository.findById(review.getPerformancePlanId())
				.orElseThrow(() -> new IllegalStateException("The appraisal performance plan no longer exists."));
		PerformanceCycle performanceCycle = performanceCycleRepository.findById(plan.getPerformanceCycleId())
				.orElseThrow(() -> new IllegalStateException("The appraisal performance cycle no longer exists."));
		List<FeedbackRequest> annualRequests = new ArrayList<>();
		List<String> annualCycleStatuses = new ArrayList<>();
		for (FeedbackRequest request : feedbackRequestRepository
				.findByEmployeeIdOrderByCreatedAtDesc(employee.getId())) {
			if (!"360".equalsIgnoreCase(request.getFeedbackType())
					|| request.getContextId() == null) {
				continue;
			}
			if ("PERFORMANCE_CYCLE".equalsIgnoreCase(request.getContextType())
					&& performanceCycle.getId().equals(request.getContextId())) {
				annualRequests.add(request);
				annualCycleStatuses.add(performanceCycle.getAnnual360Status());
				continue;
			}
			if ("FEEDBACK_CYCLE".equalsIgnoreCase(request.getContextType())) {
				Optional<FeedbackCycle> feedbackCycle = feedbackCycleRepository.findById(request.getContextId());
				if (feedbackCycle.isEmpty()) {
					log.warn("360 request {} refers to missing feedback cycle {}", request.getId(), request.getContextId());
					continue;
				}
				if (performanceCycle.getPerformanceYear().equals(feedbackCycle.get().getCycleYear())) {
					annualRequests.add(request);
					annualCycleStatuses.add(feedbackCycle.get().getStatus());
				}
			}
		}
		if (annualRequests.size() != 1) {
			if (annualRequests.size() > 1) {
				log.warn("Multiple annual 360 assignments exist for employee {} in performance year {}.",
						employee.getId(), performanceCycle.getPerformanceYear());
			}
			return false;
		}
		String cycleStatus = annualCycleStatuses.get(0);
		boolean resultsApproved = "RESULTS_APPROVED".equalsIgnoreCase(cycleStatus)
				|| "ARCHIVED".equalsIgnoreCase(cycleStatus);
		return resultsApproved && "COMPLETED".equalsIgnoreCase(annualRequests.get(0).getStatus());
	}

	private boolean requiresAnnual360(Employee employee) {
		return get360Category(employee) != null;
	}

	private String get360Category(Employee employee) {
		return Appraisal360ScoringService.categoryForTitle(getEmployeeTitle(employee));
	}

	private boolean isBranchEmployee(Employee employee) {
		String branch = employee.getBranch();
		return branch != null && !branch.isBlank() && !"corporate office".equalsIgnoreCase(branch.trim());
	}

	private List<Long> getBranchConvergenceStageReviewerIds(PerformanceReview review, Employee employee) {
		Long assignedSupervisorId = getAssignedSupervisorId(review, employee);
		if (assignedSupervisorId == null) {
			return List.of();
		}
		Employee manager = employeeRepository.findById(assignedSupervisorId).orElse(null);
		List<Employee> hierarchy = new ArrayList<>();
		Set<Long> visited = new HashSet<>();
		while (manager != null && manager.getId() != null && visited.add(manager.getId())) {
			hierarchy.add(manager);
			manager = manager.getManager();
		}

		int branchManagerIndex = findBranchStage(hierarchy, 0, "branch manager");
		int chiefOperationsIndex = findChiefBranchOperationsStage(hierarchy, branchManagerIndex + 1);
		int directorIndex = findVerticalDirectorStage(hierarchy, chiefOperationsIndex + 1);
		if (branchManagerIndex < 0 || chiefOperationsIndex < 0 || directorIndex < 0) {
			return List.of();
		}
		List<Long> reviewerIds = List.of(hierarchy.get(branchManagerIndex).getId(),
				hierarchy.get(chiefOperationsIndex).getId(), hierarchy.get(directorIndex).getId());
		if (reviewerIds.stream().distinct().count() != reviewerIds.size()) {
			return List.of();
		}
		List<Long> higherLevelReviewerIds = reviewerIds.stream()
				.filter(reviewerId -> !reviewerId.equals(assignedSupervisorId))
				.toList();
		return higherLevelReviewerIds;
	}

	private int findBranchStage(List<Employee> hierarchy, int startIndex, String requiredTitle) {
		for (int index = Math.max(startIndex, 0); index < hierarchy.size(); index++) {
			if (getEmployeeTitle(hierarchy.get(index)).contains(requiredTitle)) {
				return index;
			}
		}
		return -1;
	}

	private int findChiefBranchOperationsStage(List<Employee> hierarchy, int startIndex) {
		for (int index = Math.max(startIndex, 0); index < hierarchy.size(); index++) {
			String title = getEmployeeTitle(hierarchy.get(index));
			if (title.contains("chief") && title.contains("branch") && title.contains("operation")) {
				return index;
			}
		}
		return -1;
	}

	private int findVerticalDirectorStage(List<Employee> hierarchy, int startIndex) {
		for (int index = Math.max(startIndex, 0); index < hierarchy.size(); index++) {
			String title = getEmployeeTitle(hierarchy.get(index));
			if (title.contains("vertical director") || title.contains("director")) {
				return index;
			}
		}
		return -1;
	}

	private String getEmployeeTitle(Employee employee) {
		return ((employee.getPositionJobTitle() == null ? "" : employee.getPositionJobTitle()) + " "
				+ (employee.getDesignationCode() == null ? "" : employee.getDesignationCode()))
				.toLowerCase(Locale.ROOT);
	}

	private boolean isChiefExecutive(Long employeeId, String username) {
		boolean employeeTitleMatches = employeeRepository.findById(employeeId)
				.map(employee -> {
					String title = ((employee.getPositionJobTitle() == null ? "" : employee.getPositionJobTitle())
							+ " " + (employee.getDesignationCode() == null ? "" : employee.getDesignationCode()))
							.toLowerCase(Locale.ROOT);
					return title.contains("ceo") || title.contains("chief executive");
				})
				.orElse(false);
		if (employeeTitleMatches) {
			return true;
		}
		return userRepository.findByUsername(username)
				.map(user -> user.getUserRoles().stream()
						.map(userRole -> userRole.getRole().getRoleName())
						.filter(java.util.Objects::nonNull)
						.anyMatch(role -> "CEO".equalsIgnoreCase(role.trim())
								|| "ROLE_CEO".equalsIgnoreCase(role.trim())))
				.orElse(false);
	}

	private boolean isRatingReleaseAdministrator(String username) {
		return userRepository.findByUsername(username)
				.map(user -> user.getUserRoles().stream()
						.map(userRole -> userRole.getRole().getRoleName())
						.filter(java.util.Objects::nonNull)
						.map(role -> role.trim().toUpperCase(Locale.ROOT).replace(' ', '_')
								.replaceFirst("^ROLE_", ""))
						.anyMatch(role -> "ADMIN".equals(role) || "HR_ADMIN".equals(role)
								|| "HR_ADMINISTRATOR".equals(role) || "CHIEF_HR".equals(role)))
				.orElse(false);
	}

	private BigDecimal getCurrentConvergenceRating(PerformanceReview review) {
		if (review.getConvergedRating() != null) {
			return review.getConvergedRating();
		}
		return Boolean.TRUE.equals(review.getContractPositionReview())
				? review.getCorporateScore() : review.getManagerRating();
	}

	private void recordRatingAmendment(PerformanceReview review, Long actorEmployeeId, String username,
			BigDecimal previousRating, BigDecimal newRating, String remarks) {
		RatingConvergenceHistory history = new RatingConvergenceHistory();
		history.setPerformanceReviewId(review.getId());
		history.setPreviousRating(previousRating);
		history.setNewRating(newRating);
		history.setActorEmployeeId(actorEmployeeId);
		history.setActorUsername(username);
		history.setActorDesignation(employeeRepository.findById(actorEmployeeId)
				.map(Employee::getPositionJobTitle)
				.orElse(null));
		history.setRemarks(remarks);
		ratingConvergenceHistoryRepository.save(history);
	}

	private PerformanceReviewDTO toDTOWithReleaseGate(PerformanceReview review) {
		PerformanceReviewDTO dto = performanceReviewMapper.toDTO(review);
		performancePlanRepository.findById(review.getPerformancePlanId()).ifPresent(plan -> {
			dto.setPerformancePlanTitle(plan.getPlanTitle());
			dto.setEmployeeId(plan.getEmployeeId());
			employeeRepository.findById(plan.getEmployeeId())
					.ifPresent(employee -> dto.setSupervisorId(getAssignedSupervisorId(review, employee)));
		});
		if (review.getFinalRatingReleasedAt() == null) {
			dto.setFinalScore(null);
			dto.setCorporateScore(null);
			dto.setIndividualGoalsheetScore(null);
		}
		return dto;
	}

	private void recordRatingRelease(PerformanceReview review, String username) {
		AuditLogDTO audit = new AuditLogDTO();
		audit.setLogCode("AUD" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		audit.setUserId(userRepository.findByUsername(username).map(user -> user.getId()).orElse(null));
		audit.setUsername(username);
		audit.setActionType(AuditActionType.COMPLETED);
		audit.setEntityType(AuditEntityType.PERFORMANCE_REVIEW);
		audit.setEntityId(review.getId());
		audit.setOldValue("SIGNED_OFF");
		audit.setNewValue("RATING_RELEASED");
		audit.setDetails("Final rating " + review.getConvergedRating() + " released to employee.");
		auditLogService.createAuditLog(audit);
	}

	private void recordReviewTransition(PerformanceReview review, String username, String oldValue, String newValue) {
		AuditLogDTO audit = new AuditLogDTO();
		audit.setLogCode("AUD" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		audit.setUserId(userRepository.findByUsername(username).map(user -> user.getId()).orElse(null));
		audit.setUsername(username);
		audit.setActionType(AuditActionType.COMPLETED);
		audit.setEntityType(AuditEntityType.PERFORMANCE_REVIEW);
		audit.setEntityId(review.getId());
		audit.setOldValue(oldValue);
		audit.setNewValue(newValue);
		auditLogService.createAuditLog(audit);
	}

	private void sendRatingReleaseNotification(PerformanceReview review, Long employeeId) {
		NotificationDTO notification = new NotificationDTO();
		notification.setNotificationCode("NTF" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
		notification.setEmployeeId(employeeId);
		notification.setNotificationType("FINAL_RATING_RELEASED");
		notification.setSubject("Your final performance rating is available");
		notification.setMessage("Your final performance rating " + review.getConvergedRating() + " has been released.");
		notification.setLink("/performance-reviews/all");
		notification.setPriority("HIGH");
		notificationService.createNotification(notification);
	}

	@Override
	public void activatePerformanceReview(Long id) {
		PerformanceReview review = performanceReviewRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance review not found with ID: " + id));
		review.setStatus(ReviewStatus.DRAFT);
		performanceReviewRepository.save(review);
		log.info("Performance review activated successfully. ID: {}", id);
	}
}
