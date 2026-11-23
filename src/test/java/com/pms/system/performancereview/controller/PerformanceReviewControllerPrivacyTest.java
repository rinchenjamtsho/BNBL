package com.pms.system.performancereview.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.dto.PerformancePlanDTO;
import com.pms.system.pms.dto.RatingConvergenceHistoryDTO;
import com.pms.system.performanceplan.service.PerformancePlanService;
import com.pms.system.performancereview.service.ExecutiveFinalRatingService;
import com.pms.system.performancereview.service.PerformanceReviewService;
import com.pms.system.pms.dto.PerformanceReviewDTO;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.entity.Employee;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

class PerformanceReviewControllerPrivacyTest {

	@Test
	void hidesUnreleasedSupervisorRatingFromEmployee() {
		PerformanceReviewDTO review = reviewForEmployee(11L);
		PerformanceReviewService reviewService = mock(PerformanceReviewService.class);
		PerformanceReviewController controller = controllerFor("EMP011", "employee@example.com",
				employee(11L), List.of(), review, reviewService);
		ExtendedModelMap model = new ExtendedModelMap();

		controller.showAllPerformanceReviews(model, () -> "EMP011");

		List<PerformanceReviewDTO> reviews = (List<PerformanceReviewDTO>) model.getAttribute("reviews");
		assertEquals(1, reviews.size());
		assertNull(reviews.get(0).getManagerRating());
		verify(reviewService, never()).getRatingConvergenceHistory(1L);
	}

	@Test
	void keepsUnreleasedSupervisorRatingVisibleToDirectSupervisor() {
		Employee subordinate = employee(11L);
		PerformanceReviewDTO review = reviewForEmployee(11L);
		PerformanceReviewController controller = controllerFor("MGR099", "manager@example.com",
				employee(99L), List.of(subordinate), review);
		ExtendedModelMap model = new ExtendedModelMap();

		controller.showAllPerformanceReviews(model, () -> "MGR099");

		List<PerformanceReviewDTO> reviews = (List<PerformanceReviewDTO>) model.getAttribute("reviews");
		assertEquals(1, reviews.size());
		assertEquals(2.5, reviews.get(0).getManagerRating());
	}

	@Test
	void exposesOnlyFinalRatingToEmployeeAfterRelease() {
		PerformanceReviewDTO review = reviewForEmployee(11L);
		review.setConvergedRating(3.0);
		review.setFinalRatingReleasedAt(LocalDateTime.now().toString());
		PerformanceReviewService reviewService = mock(PerformanceReviewService.class);
		List<RatingConvergenceHistoryDTO> history = List.of(new RatingConvergenceHistoryDTO(
				2.5, 3.0, "MGR099", "Manager", "Reviewed final rating.", LocalDateTime.now()));
		when(reviewService.getRatingConvergenceHistory(1L)).thenReturn(history);
		PerformanceReviewController controller = controllerFor("EMP011", "employee@example.com",
				employee(11L), List.of(), review, reviewService);
		ExtendedModelMap model = new ExtendedModelMap();

		controller.showAllPerformanceReviews(model, () -> "EMP011");

		List<PerformanceReviewDTO> reviews = (List<PerformanceReviewDTO>) model.getAttribute("reviews");
		assertNull(reviews.get(0).getManagerRating());
		assertEquals(3.0, reviews.get(0).getConvergedRating());
		assertEquals(history, reviews.get(0).getRatingHistory());
	}

	@Test
	void hidesUnreleasedSupervisorRatingFromEmployeeInReviewEditor() {
		PerformanceReviewService reviewService = mock(PerformanceReviewService.class);
		PerformancePlanService planService = mock(PerformancePlanService.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		PerformanceReviewDTO review = reviewForEmployee(11L);
		review.setPerformancePlanId(5L);
		PerformancePlanDTO plan = new PerformancePlanDTO();
		plan.setId(5L);
		plan.setEmployeeId(11L);
		User user = new User();
		user.setEmailAddress("employee@example.com");
		when(userRepository.findByUsername("EMP011")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("employee@example.com"))
				.thenReturn(List.of(employee(11L)));
		when(employeeRepository.findAll()).thenReturn(List.of());
		when(reviewService.getPerformanceReviewById(1L)).thenReturn(review);
		when(planService.getPerformancePlanById(5L)).thenReturn(plan);
		when(planService.getByEmployeeId(11L)).thenReturn(List.of());
		PerformanceReviewController controller = new PerformanceReviewController(reviewService, planService,
				userRepository, employeeRepository, mock(PerformanceCycleRepository.class),
				mock(ExecutiveFinalRatingService.class), mock(com.pms.system.audit.service.AuditLogService.class),
				mock(com.pms.system.performancereview.service.RatingDistributionExportService.class));
		ExtendedModelMap model = new ExtendedModelMap();

		controller.edit(1L, model, () -> "EMP011");

		assertNull(((PerformanceReviewDTO) model.getAttribute("review")).getManagerRating());
		assertNull(((PerformanceReviewDTO) model.getAttribute("review")).getFeedback360Score());
		assertNull(((PerformanceReviewDTO) model.getAttribute("review")).getFeedback360WeightPercent());
	}

	@Test
	void executiveRatingResolvesEmployeeCodeWhenAccountEmailIsDuplicated() {
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		ExecutiveFinalRatingService executiveFinalRatingService = mock(ExecutiveFinalRatingService.class);
		User user = new User();
		user.setEmailAddress("shared@example.com");
		Employee executive = employee(11L);
		when(userRepository.findByUsername("2022090108")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("shared@example.com"))
				.thenReturn(List.of(executive, employee(12L)));
		when(employeeRepository.findByEmployeeCodeIgnoreCase("2022090108"))
				.thenReturn(Optional.of(executive));
		when(employeeRepository.findDesignationNameByEmployeeId(11L)).thenReturn(Optional.of("CEO"));
		when(executiveFinalRatingService.getFinalRatings(11L)).thenReturn(List.of());

		PerformanceReviewController controller = new PerformanceReviewController(
				mock(PerformanceReviewService.class),
				mock(PerformancePlanService.class),
				userRepository,
				employeeRepository,
				mock(PerformanceCycleRepository.class),
				executiveFinalRatingService,
				mock(com.pms.system.audit.service.AuditLogService.class),
				mock(com.pms.system.performancereview.service.RatingDistributionExportService.class));
		ExtendedModelMap model = new ExtendedModelMap();

		String view = controller.showMyExecutiveFinalRating(model, () -> "2022090108");

		assertEquals("performancereview/executive-final-rating", view);
		verify(executiveFinalRatingService).getFinalRatings(11L);
	}

	@Test
	void opensFinalRatingPageForChief() {
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		ExecutiveFinalRatingService executiveFinalRatingService = mock(ExecutiveFinalRatingService.class);
		User user = new User();
		user.setEmailAddress("chief@example.com");
		Employee chief = employee(11L);
		when(userRepository.findByUsername("CHIEF011")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("chief@example.com")).thenReturn(List.of(chief));
		when(employeeRepository.findDesignationNameByEmployeeId(11L))
				.thenReturn(Optional.of("Chief Financial Officer"));
		when(executiveFinalRatingService.getFinalRatings(11L)).thenReturn(List.of());
		PerformanceReviewController controller = new PerformanceReviewController(
				mock(PerformanceReviewService.class),
				mock(PerformancePlanService.class),
				userRepository,
				employeeRepository,
				mock(PerformanceCycleRepository.class),
				executiveFinalRatingService,
				mock(com.pms.system.audit.service.AuditLogService.class),
				mock(com.pms.system.performancereview.service.RatingDistributionExportService.class));

		String view = controller.showMyExecutiveFinalRating(new ExtendedModelMap(), () -> "CHIEF011");

		assertEquals("performancereview/executive-final-rating", view);
		verify(executiveFinalRatingService).getFinalRatings(11L);
	}

	@Test
	void opensSeparateFinal360PageForDirector() {
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		ExecutiveFinalRatingService executiveFinalRatingService = mock(ExecutiveFinalRatingService.class);
		User user = new User();
		user.setEmailAddress("director@example.com");
		Employee director = employee(11L);
		when(userRepository.findByUsername("DIR011")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("director@example.com")).thenReturn(List.of(director));
		when(employeeRepository.findDesignationNameByEmployeeId(11L)).thenReturn(Optional.of("Director"));
		when(executiveFinalRatingService.getFinal360Ratings(11L)).thenReturn(List.of());
		PerformanceReviewController controller = new PerformanceReviewController(
				mock(PerformanceReviewService.class),
				mock(PerformancePlanService.class),
				userRepository,
				employeeRepository,
				mock(PerformanceCycleRepository.class),
				executiveFinalRatingService,
				mock(com.pms.system.audit.service.AuditLogService.class),
				mock(com.pms.system.performancereview.service.RatingDistributionExportService.class));

		String view = controller.showMyExecutiveFinal360Rating(new ExtendedModelMap(), () -> "DIR011");

		assertEquals("performancereview/executive-final-360-rating", view);
		verify(executiveFinalRatingService).getFinal360Ratings(11L);
	}

	@Test
	void opensFinal360PageForExecutiveWithoutApprovedSummary() {
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		ExecutiveFinalRatingService executiveFinalRatingService = mock(ExecutiveFinalRatingService.class);
		User user = new User();
		user.setEmailAddress("ceo@example.com");
		Employee chiefExecutive = employee(11L);
		when(userRepository.findByUsername("CEO011")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("ceo@example.com")).thenReturn(List.of(chiefExecutive));
		when(employeeRepository.findDesignationNameByEmployeeId(11L)).thenReturn(Optional.of("Chief Executive Officer"));
		when(executiveFinalRatingService.getFinal360Ratings(11L)).thenReturn(List.of());
		PerformanceReviewController controller = new PerformanceReviewController(
				mock(PerformanceReviewService.class),
				mock(PerformancePlanService.class),
				userRepository,
				employeeRepository,
				mock(PerformanceCycleRepository.class),
				executiveFinalRatingService,
				mock(com.pms.system.audit.service.AuditLogService.class),
				mock(com.pms.system.performancereview.service.RatingDistributionExportService.class));
		ExtendedModelMap model = new ExtendedModelMap();

		String view = controller.showMyExecutiveFinal360Rating(model, () -> "CEO011");

		assertEquals("performancereview/executive-final-360-rating", view);
		assertEquals(List.of(), model.getAttribute("final360Reports"));
		verify(executiveFinalRatingService).getFinal360Ratings(11L);
	}

	private PerformanceReviewDTO reviewForEmployee(Long employeeId) {
		PerformanceReviewDTO review = new PerformanceReviewDTO();
		review.setId(1L);
		review.setEmployeeId(employeeId);
		review.setManagerRating(2.5);
		review.setFeedback360Score(4.0);
		review.setFeedback360WeightPercent(20.0);
		review.setFinalRatingReleasedAt(null);
		return review;
	}

	private PerformanceReviewController controllerFor(String username, String email, Employee currentEmployee,
			List<Employee> directReports, PerformanceReviewDTO review) {
		return controllerFor(username, email, currentEmployee, directReports, review,
				mock(PerformanceReviewService.class));
	}

	private PerformanceReviewController controllerFor(String username, String email, Employee currentEmployee,
			List<Employee> directReports, PerformanceReviewDTO review, PerformanceReviewService reviewService) {
		PerformancePlanService planService = mock(PerformancePlanService.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		User user = new User();
		user.setEmailAddress(email);
		when(userRepository.findByUsername(username)).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase(email)).thenReturn(List.of(currentEmployee));
		when(employeeRepository.findByManagerId(currentEmployee.getId())).thenReturn(directReports);
		when(reviewService.getAllPerformanceReviews()).thenReturn(List.of(review));

		return new PerformanceReviewController(reviewService, planService, userRepository, employeeRepository,
				mock(PerformanceCycleRepository.class), mock(ExecutiveFinalRatingService.class),
				mock(com.pms.system.audit.service.AuditLogService.class),
				mock(com.pms.system.performancereview.service.RatingDistributionExportService.class));
	}

	private Employee employee(Long id) {
		Employee employee = new Employee();
		employee.setId(id);
		return employee;
	}
}
