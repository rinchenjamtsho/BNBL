package com.pms.system.performancereview.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.enums.ReviewStatus;
import com.pms.system.master.repository.DesignationGroupingRepository;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.EmployeeGroup;
import com.pms.system.pms.entity.FeedbackCycle;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.entity.RatingConvergenceHistory;
import com.pms.system.pms.dto.RatingDistributionDTO;
import com.pms.system.pms.mapper.PerformanceReviewMapper;
import com.pms.system.pms.repository.FeedbackCycleRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;
import com.pms.system.pms.repository.RatingConvergenceHistoryRepository;
import com.pms.system.performancereview.service.PerformanceReviewSupervisorResolver;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class PerformanceReviewConvergenceServiceTest {

	@Mock
	private PerformanceReviewRepository performanceReviewRepository;
	@Mock
	private RatingConvergenceHistoryRepository ratingConvergenceHistoryRepository;
	@Mock
	private PerformancePlanRepository performancePlanRepository;
	@Mock
	private PerformanceReviewMapper performanceReviewMapper;
	@Mock
	private EmployeeRepository employeeRepository;
	@Mock
	private NotificationService notificationService;
	@Mock
	private AuditLogService auditLogService;
	@Mock
	private UserRepository userRepository;
	@Mock
	private FeedbackRequestRepository feedbackRequestRepository;
	@Mock
	private FeedbackCycleRepository feedbackCycleRepository;
	@Mock
	private PerformanceCycleRepository performanceCycleRepository;
	@Mock
	private DesignationGroupingRepository designationGroupingRepository;
	@Mock
	private PerformanceReviewSupervisorResolver supervisorResolver;

	@InjectMocks
	private PerformanceReviewServiceImpl service;

	@BeforeEach
	void defaultToTheCurrentSupervisorWhenNoTransferApplies() {
		lenient().when(supervisorResolver.resolveTransferSupervisor(any(), any())).thenReturn(null);
	}

	@Test
	void higherLevelSupervisorCanAmendRatingWithRemarksAndHistory() {
		PerformanceReview review = readyForConvergence();
		Employee employee = employee(5L, "Employee");
		Employee supervisor = employee(7L, "Supervisor");
		Employee director = employee(8L, "Vertical Director");
		employee.setManager(supervisor);
		supervisor.setManager(director);
		when(performanceReviewRepository.findById(1L)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(10L)).thenReturn(Optional.of(planFor(5L)));
		when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee));
		when(employeeRepository.findById(7L)).thenReturn(Optional.of(supervisor));
		when(employeeRepository.findById(8L)).thenReturn(Optional.of(director));

		service.convergeRating(1L, 8L, 2.25, "Adjusted after vertical review.", "DIRECTOR008");

		assertEquals(new BigDecimal("2.25"), review.getConvergedRating());
		assertNull(review.getConvergenceFinalizedAt());
		ArgumentCaptor<RatingConvergenceHistory> historyCaptor = ArgumentCaptor.forClass(RatingConvergenceHistory.class);
		verify(ratingConvergenceHistoryRepository).save(historyCaptor.capture());
		assertEquals(new BigDecimal("3.75"), historyCaptor.getValue().getPreviousRating());
		assertEquals(new BigDecimal("2.25"), historyCaptor.getValue().getNewRating());
		assertEquals("Adjusted after vertical review.", historyCaptor.getValue().getRemarks());
	}

	@Test
	void ceoConvergenceFinalizesRating() {
		PerformanceReview review = readyForConvergence();
		Employee employee = employee(5L, "Employee");
		Employee supervisor = employee(7L, "Supervisor");
		Employee ceo = employee(99L, "Chief Executive Officer");
		employee.setManager(supervisor);
		when(performanceReviewRepository.findById(1L)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(10L)).thenReturn(Optional.of(planFor(5L)));
		when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee));
		when(employeeRepository.findById(99L)).thenReturn(Optional.of(ceo));

		service.convergeRating(1L, 99L, 3.5, "CEO final review.", "CEO099");

		assertEquals(new BigDecimal("4"), review.getConvergedRating());
		assertNotNull(review.getConvergenceFinalizedAt());
		assertEquals("CEO099", review.getConvergenceFinalizedBy());
		ArgumentCaptor<RatingConvergenceHistory> historyCaptor = ArgumentCaptor.forClass(RatingConvergenceHistory.class);
		verify(ratingConvergenceHistoryRepository).save(historyCaptor.capture());
		assertEquals(new BigDecimal("3.50"), historyCaptor.getValue().getNewRating());
	}

	@Test
	void nonBranchConvergenceRequiresEachReportingLevelBeforeTheCeo() {
		PerformanceReview review = readyForConvergence();
		Employee employee = employee(5L, "Employee");
		Employee supervisor = employee(7L, "Supervisor");
		Employee director = employee(8L, "Vertical Director");
		Employee ceo = employee(99L, "Chief Executive Officer");
		employee.setManager(supervisor);
		supervisor.setManager(director);
		director.setManager(ceo);
		when(performanceReviewRepository.findById(1L)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(10L)).thenReturn(Optional.of(planFor(5L)));
		when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee));
		when(employeeRepository.findById(7L)).thenReturn(Optional.of(supervisor));
		when(employeeRepository.findById(8L)).thenReturn(Optional.of(director));
		when(employeeRepository.findById(99L)).thenReturn(Optional.of(ceo));
		when(ratingConvergenceHistoryRepository
				.findByPerformanceReviewIdOrderByCreatedAtAscIdAsc(1L)).thenReturn(java.util.List.of());

		assertFalse(service.canConvergeRating(1L, 99L, "CEO099"));
		assertTrue(service.canConvergeRating(1L, 8L, "DIRECTOR008"));

		when(ratingConvergenceHistoryRepository
				.findByPerformanceReviewIdOrderByCreatedAtAscIdAsc(1L)).thenReturn(java.util.List.of(history(8L)));
		assertTrue(service.canConvergeRating(1L, 99L, "CEO099"));
	}

	@Test
	void convergenceRequiresAnAncestorReviewerAndMandatoryRemarks() {
		PerformanceReview review = readyForConvergence();
		Employee employee = employee(5L, "Employee");
		Employee supervisor = employee(7L, "Supervisor");
		employee.setManager(supervisor);
		when(performanceReviewRepository.findById(1L)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(10L)).thenReturn(Optional.of(planFor(5L)));
		when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee));
		when(employeeRepository.findById(7L)).thenReturn(Optional.of(supervisor));
		when(employeeRepository.findById(8L)).thenReturn(Optional.empty());
		when(userRepository.findByUsername("OTHER008")).thenReturn(Optional.empty());

		assertThrows(IllegalArgumentException.class,
				() -> service.convergeRating(1L, 8L, 3.0, " ", "OTHER008"));
		assertThrows(IllegalStateException.class,
				() -> service.convergeRating(1L, 8L, 3.0, "Not in the reporting chain.", "OTHER008"));
	}

	@Test
	void convergenceRatingsRejectMoreThanTwoDecimalPlaces() {
		assertThrows(IllegalArgumentException.class,
				() -> service.convergeRating(1L, 8L, 3.125, "Calibration.", "DIRECTOR008"));
	}

	@Test
	void branchConvergenceRequiresEachReviewStageInOrder() {
		PerformanceReview review = readyForConvergence();
		Employee employee = employee(5L, "Employee");
		employee.setBranch("Paro Branch");
		Employee supervisor = employee(7L, "Supervisor");
		Employee branchManager = employee(8L, "Branch Manager");
		Employee chiefBranchOperations = employee(9L, "Chief Branch Operations");
		Employee director = employee(10L, "Vertical Director");
		Employee ceo = employee(99L, "Chief Executive Officer");
		employee.setManager(supervisor);
		supervisor.setManager(branchManager);
		branchManager.setManager(chiefBranchOperations);
		chiefBranchOperations.setManager(director);
		director.setManager(ceo);
		when(performanceReviewRepository.findById(1L)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(10L)).thenReturn(Optional.of(planFor(5L)));
		when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee));
		when(employeeRepository.findById(7L)).thenReturn(Optional.of(supervisor));
		when(employeeRepository.findById(8L)).thenReturn(Optional.of(branchManager));
		when(employeeRepository.findById(9L)).thenReturn(Optional.of(chiefBranchOperations));
		when(employeeRepository.findById(10L)).thenReturn(Optional.of(director));
		when(employeeRepository.findById(99L)).thenReturn(Optional.of(ceo));
		when(ratingConvergenceHistoryRepository
				.findByPerformanceReviewIdOrderByCreatedAtAscIdAsc(1L)).thenReturn(java.util.List.of());

		assertTrue(service.canConvergeRating(1L, 8L, "BM008"));
		assertFalse(service.canConvergeRating(1L, 9L, "CHIEF009"));
		assertFalse(service.canConvergeRating(1L, 10L, "DIRECTOR010"));
		assertFalse(service.canConvergeRating(1L, 99L, "CEO099"));

		when(ratingConvergenceHistoryRepository
				.findByPerformanceReviewIdOrderByCreatedAtAscIdAsc(1L)).thenReturn(java.util.List.of(history(8L)));
		assertTrue(service.canConvergeRating(1L, 9L, "CHIEF009"));
		assertFalse(service.canConvergeRating(1L, 10L, "DIRECTOR010"));
		assertFalse(service.canConvergeRating(1L, 99L, "CEO099"));

		when(ratingConvergenceHistoryRepository
				.findByPerformanceReviewIdOrderByCreatedAtAscIdAsc(1L)).thenReturn(
						java.util.List.of(history(8L), history(9L)));
		assertTrue(service.canConvergeRating(1L, 10L, "DIRECTOR010"));
		assertFalse(service.canConvergeRating(1L, 99L, "CEO099"));
		when(ratingConvergenceHistoryRepository
				.findByPerformanceReviewIdOrderByCreatedAtAscIdAsc(1L)).thenReturn(
						java.util.List.of(history(8L), history(9L), history(10L)));
		assertTrue(service.canConvergeRating(1L, 99L, "CEO099"));
	}

	@Test
	void branchConvergenceIsBlockedWhenRequiredReviewRolesAreMissingFromTheHierarchy() {
		PerformanceReview review = readyForConvergence();
		Employee employee = employee(5L, "Employee");
		employee.setBranch("Paro Branch");
		Employee supervisor = employee(7L, "Supervisor");
		Employee ceo = employee(99L, "Chief Executive Officer");
		employee.setManager(supervisor);
		supervisor.setManager(ceo);
		when(performanceReviewRepository.findById(1L)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(10L)).thenReturn(Optional.of(planFor(5L)));
		when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee));
		when(employeeRepository.findById(7L)).thenReturn(Optional.of(supervisor));
		when(employeeRepository.findById(99L)).thenReturn(Optional.of(ceo));

		assertFalse(service.canConvergeRating(1L, 99L, "CEO099"));
	}

	@Test
	void branchManagerWhoAssignedTheRatingCannotReviewItAgainAtConvergence() {
		PerformanceReview review = readyForConvergence();
		Employee employee = employee(5L, "Employee");
		employee.setBranch("Paro Branch");
		Employee branchManager = employee(7L, "Branch Manager");
		Employee chiefBranchOperations = employee(9L, "Chief Branch Operations");
		Employee director = employee(10L, "Vertical Director");
		Employee ceo = employee(99L, "Chief Executive Officer");
		employee.setManager(branchManager);
		branchManager.setManager(chiefBranchOperations);
		chiefBranchOperations.setManager(director);
		director.setManager(ceo);
		when(performanceReviewRepository.findById(1L)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(10L)).thenReturn(Optional.of(planFor(5L)));
		when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee));
		when(employeeRepository.findById(7L)).thenReturn(Optional.of(branchManager));
		when(employeeRepository.findById(9L)).thenReturn(Optional.of(chiefBranchOperations));
		when(ratingConvergenceHistoryRepository
				.findByPerformanceReviewIdOrderByCreatedAtAscIdAsc(1L)).thenReturn(java.util.List.of());

		assertFalse(service.canConvergeRating(1L, 7L, "BM007"));
		assertTrue(service.canConvergeRating(1L, 9L, "CHIEF009"));
	}

	@Test
	void required360MustBeCompletedAndApprovedBeforeConvergenceAndRelease() {
		PerformanceReview review = readyForConvergence();
		Employee employee = employee(5L, "Chief");
		employee.setEmployeeGroup(EmployeeGroup.builder().groupCode("GROUP_B").groupName("Group B").build());
		Employee ceo = employee(99L, "Chief Executive Officer");
		PerformancePlan plan = planFor(5L);
		plan.setPerformanceCycleId(50L);
		PerformanceCycle performanceCycle = new PerformanceCycle();
		performanceCycle.setPerformanceYear(2026);
		FeedbackRequest feedbackRequest = new FeedbackRequest();
		feedbackRequest.setEmployeeId(5L);
		feedbackRequest.setFeedbackType("360");
		feedbackRequest.setContextType("FEEDBACK_CYCLE");
		feedbackRequest.setContextId(60L);
		feedbackRequest.setStatus("PENDING");
		FeedbackCycle feedbackCycle = new FeedbackCycle();
		feedbackCycle.setCycleYear(2026);
		feedbackCycle.setStatus("CLOSED");
		when(performanceReviewRepository.findById(1L)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(10L)).thenReturn(Optional.of(plan));
		when(performanceCycleRepository.findById(50L)).thenReturn(Optional.of(performanceCycle));
		when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee));
		when(employeeRepository.findById(99L)).thenReturn(Optional.of(ceo));
		when(feedbackRequestRepository.findByEmployeeIdOrderByCreatedAtDesc(5L))
				.thenReturn(java.util.List.of(feedbackRequest));
		when(feedbackCycleRepository.findById(60L)).thenReturn(Optional.of(feedbackCycle));
		when(userRepository.findByUsername("HR001")).thenReturn(Optional.of(userWithRole("HR_ADMIN")));

		assertFalse(service.canConvergeRating(1L, 99L, "CEO099"));
		assertThrows(IllegalStateException.class, () -> service.releaseFinalRating(1L, "HR001"));

		feedbackRequest.setStatus("COMPLETED");
		assertFalse(service.canConvergeRating(1L, 99L, "CEO099"));
		feedbackCycle.setStatus("RESULTS_APPROVED");
		assertTrue(service.canConvergeRating(1L, 99L, "CEO099"));
		review.setConvergenceFinalizedAt(LocalDateTime.now());
		review.setConvergedRating(new BigDecimal("3"));
		service.releaseFinalRating(1L, "HR001");
		assertEquals(ReviewStatus.COMPLETED, review.getStatus());
	}

	@Test
	void releasedRatingDistributionCountsOnlyValidFinalRatings() {
		PerformanceReview ratingTwo = releasedReview(1L, new BigDecimal("2"));
		PerformanceReview ratingFive = releasedReview(2L, new BigDecimal("5.0"));
		PerformanceReview missingRating = releasedReview(3L, null);
		PerformanceReview nonIntegerRating = releasedReview(4L, new BigDecimal("3.5"));
		when(performanceReviewRepository.findByFinalRatingReleasedAtIsNotNull())
				.thenReturn(java.util.List.of(ratingTwo, ratingFive, missingRating, nonIntegerRating));

		java.util.List<RatingDistributionDTO> distribution = service.getReleasedRatingDistribution(null);

		assertEquals(5, distribution.size());
		assertEquals(1L, distribution.get(1).count());
		assertEquals(50.0, distribution.get(1).percentage());
		assertEquals(1L, distribution.get(4).count());
		assertEquals(50.0, distribution.get(4).percentage());
		assertEquals(0L, distribution.get(0).count());
	}

	@Test
	void releasedRatingDistributionCanBeFilteredByPerformanceCycle() {
		when(performanceReviewRepository.findReleasedByPerformanceCycleId(2026L))
				.thenReturn(java.util.List.of(releasedReview(5L, new BigDecimal("4"))));

		java.util.List<RatingDistributionDTO> distribution = service.getReleasedRatingDistribution(2026L);

		assertEquals(1L, distribution.get(3).count());
		assertEquals(100.0, distribution.get(3).percentage());
		verify(performanceReviewRepository).findReleasedByPerformanceCycleId(2026L);
	}

	@Test
	void onlyHrAdministratorCanReleaseAfterCeoConvergence() {
		PerformanceReview review = readyForConvergence();
		review.setConvergenceFinalizedAt(LocalDateTime.now());
		review.setConvergenceFinalizedBy("CEO099");
		review.setConvergedRating(new BigDecimal("3"));
		Employee employee = employee(5L, "Employee");
		when(performanceReviewRepository.findById(1L)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(10L)).thenReturn(Optional.of(planFor(5L)));
		when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee));
		when(userRepository.findByUsername("EMPLOYEE005")).thenReturn(Optional.empty());
		when(userRepository.findByUsername("HR001")).thenReturn(Optional.of(userWithRole("HR_ADMIN")));

		assertThrows(IllegalStateException.class, () -> service.releaseFinalRating(1L, "EMPLOYEE005"));
		service.releaseFinalRating(1L, "HR001");

		assertEquals(ReviewStatus.COMPLETED, review.getStatus());
		assertNotNull(review.getFinalRatingReleasedAt());
		assertEquals("HR001", review.getFinalRatingReleasedBy());
		verify(notificationService).createNotification(any());
	}

	@Test
	void refusesToReleaseFractionalConvergedRatings() {
		PerformanceReview review = readyForConvergence();
		review.setConvergenceFinalizedAt(LocalDateTime.now());
		review.setConvergedRating(new BigDecimal("3.5"));
		when(performanceReviewRepository.findById(1L)).thenReturn(Optional.of(review));
		when(performancePlanRepository.findById(10L)).thenReturn(Optional.of(planFor(5L)));
		when(employeeRepository.findById(5L)).thenReturn(Optional.of(employee(5L, "Employee")));
		when(userRepository.findByUsername("HR001")).thenReturn(Optional.of(userWithRole("HR_ADMIN")));

		assertThrows(IllegalStateException.class, () -> service.releaseFinalRating(1L, "HR001"));

		assertNull(review.getFinalRatingReleasedAt());
		verify(performanceReviewRepository, org.mockito.Mockito.never()).save(review);
		verify(notificationService, org.mockito.Mockito.never()).createNotification(any());
	}

	private PerformanceReview readyForConvergence() {
		PerformanceReview review = new PerformanceReview();
		review.setId(1L);
		review.setPerformancePlanId(10L);
		review.setStatus(ReviewStatus.MANAGER_ASSESSMENT_COMPLETED);
		review.setManagerRating(new BigDecimal("3.75"));
		review.setConvergedRating(new BigDecimal("3.75"));
		review.setEmployeeSignedOffAt(LocalDateTime.now());
		review.setSupervisorSignedOffAt(LocalDateTime.now());
		review.setContractPositionReview(false);
		return review;
	}

	private PerformancePlan planFor(Long employeeId) {
		PerformancePlan plan = new PerformancePlan();
		plan.setEmployeeId(employeeId);
		return plan;
	}

	private Employee employee(Long id, String title) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setPositionJobTitle(title);
		return employee;
	}

	private RatingConvergenceHistory history(Long actorEmployeeId) {
		RatingConvergenceHistory history = new RatingConvergenceHistory();
		history.setActorEmployeeId(actorEmployeeId);
		return history;
	}

	private PerformanceReview releasedReview(Long id, BigDecimal rating) {
		PerformanceReview review = new PerformanceReview();
		review.setId(id);
		review.setConvergedRating(rating);
		review.setFinalRatingReleasedAt(LocalDateTime.now());
		return review;
	}

	private User userWithRole(String roleName) {
		User user = new User();
		Role role = new Role();
		role.setRoleName(roleName);
		user.addRole(role);
		return user;
	}
}
