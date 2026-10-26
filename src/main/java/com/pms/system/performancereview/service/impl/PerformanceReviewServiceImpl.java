package com.pms.system.performancereview.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.enums.ReviewStatus;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.audit.service.AuditLogService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.performancereview.service.PerformanceReviewService;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.dto.PerformanceReviewDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.mapper.PerformanceReviewMapper;
import com.pms.system.user.repository.UserRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceReviewServiceImpl implements PerformanceReviewService {

	private final PerformanceReviewRepository performanceReviewRepository;
	private final PerformancePlanRepository performancePlanRepository;
	private final PerformanceReviewMapper performanceReviewMapper;
	private final EmployeeRepository employeeRepository;
	private final NotificationService notificationService;
	private final AuditLogService auditLogService;
	private final UserRepository userRepository;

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
		if (Boolean.TRUE.equals(review.getContractPositionReview())) {
			validateRating(corporateScore);
			review.setCorporateScore(BigDecimal.valueOf(corporateScore));
		} else {
			validateRating(rating);
			review.setManagerRating(BigDecimal.valueOf(rating));
		}
		review.setManagerComments(comments);
		ReviewStatus nextStatus = ReviewStatus.MANAGER_ASSESSMENT_COMPLETED;
		review.setStatus(nextStatus);
		performanceReviewRepository.save(review);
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
			review.setEmployeeSignedOffAt(LocalDateTime.now());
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
			review.setSupervisorSignedOffAt(LocalDateTime.now());
			review.setSupervisorSignedOffBy(username);
			review.setReviewedAt(LocalDateTime.now());
			review.setReviewedBy(username);
			performanceReviewRepository.save(review);
			recordReviewTransition(review, username, "AWAITING_SUPERVISOR_SIGN_OFF", "SUPERVISOR_SIGNED_OFF");
		}
	}

	@Override
	public void releaseFinalRating(Long id, Long supervisorId, String username) {
		PerformanceReview review = getReview(id);
		Employee employee = getSubjectEmployee(review);
		if (!isAssignedSupervisor(review, employee, supervisorId)) {
			throw new IllegalStateException("Only the assigned supervisor can release this rating.");
		}
		if (review.getEmployeeSignedOffAt() == null || review.getSupervisorSignedOffAt() == null) {
			throw new IllegalStateException("Both employee and supervisor sign-offs are required before rating release.");
		}
		if (!hasManualAppraiserRating(review)) {
			throw new IllegalStateException("The appraiser's rating is required before release.");
		}
		if (review.getFinalRatingReleasedAt() == null) {
			review.setFinalRatingReleasedAt(LocalDateTime.now());
			review.setFinalRatingReleasedBy(username);
			review.setStatus(ReviewStatus.COMPLETED);
			performanceReviewRepository.save(review);
			recordRatingRelease(review, username);
			sendRatingReleaseNotification(review, employee.getId());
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
		if (rating == null || rating < 1 || rating > 5) {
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
		Long assignedId = Boolean.TRUE.equals(review.getContractPositionReview())
				? review.getFinalSupervisorId()
				: employee.getManager() == null ? null : employee.getManager().getId();
		return assignedId != null && assignedId.equals(actorId);
	}

	private PerformanceReviewDTO toDTOWithReleaseGate(PerformanceReview review) {
		PerformanceReviewDTO dto = performanceReviewMapper.toDTO(review);
		performancePlanRepository.findById(review.getPerformancePlanId()).ifPresent(plan -> {
			dto.setPerformancePlanTitle(plan.getPlanTitle());
			dto.setEmployeeId(plan.getEmployeeId());
			if (Boolean.TRUE.equals(review.getContractPositionReview())) {
				dto.setSupervisorId(review.getFinalSupervisorId());
			} else {
				employeeRepository.findById(plan.getEmployeeId()).ifPresent(employee -> {
					if (employee.getManager() != null) {
						dto.setSupervisorId(employee.getManager().getId());
					}
				});
			}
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
		audit.setDetails("Final rating " + review.getFinalScore() + " released to employee.");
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
		notification.setMessage("Your final performance rating " + review.getFinalScore() + " has been released.");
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
