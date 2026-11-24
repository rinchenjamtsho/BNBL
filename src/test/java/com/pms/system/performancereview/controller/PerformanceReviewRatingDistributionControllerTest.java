package com.pms.system.performancereview.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.util.Optional;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.performanceplan.service.PerformancePlanService;
import com.pms.system.performancereview.service.ExecutiveFinalRatingService;
import com.pms.system.performancereview.service.PerformanceReviewService;
import com.pms.system.performancereview.service.RatingDistributionExportService;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.dto.RatingDistributionDTO;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

class PerformanceReviewRatingDistributionControllerTest {

	@Test
	void ratingDistributionIsRestrictedToExecutivesAndHrAdministrators() {
		PerformanceReviewService reviewService = mock(PerformanceReviewService.class);
		UserRepository userRepository = mock(UserRepository.class);
		User hrAdmin = userWithRole("HR_ADMIN");
		User ceo = userWithRole("CEO");
		User employee = new User();
		when(userRepository.findByUsername("HR001")).thenReturn(Optional.of(hrAdmin));
		when(userRepository.findByUsername("CEO001")).thenReturn(Optional.of(ceo));
		when(userRepository.findByUsername("EMP001")).thenReturn(Optional.of(employee));
		PerformanceCycleRepository cycleRepository = mock(PerformanceCycleRepository.class);
		when(cycleRepository.findAllByOrderByPerformanceYearDescStartDateDesc()).thenReturn(List.of());
		when(cycleRepository.existsById(2026L)).thenReturn(true);
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setCycleName("Annual Cycle");
		cycle.setPerformanceYear(2026);
		when(cycleRepository.findById(2026L)).thenReturn(Optional.of(cycle));
		when(reviewService.getReleasedRatingDistribution(null))
				.thenReturn(List.of(new RatingDistributionDTO(1, 2, 100.0)));
		when(reviewService.getReleasedRatingDistribution(2026L))
				.thenReturn(List.of(new RatingDistributionDTO(4, 3, 100.0)));
		AuditLogService auditLogService = mock(AuditLogService.class);
		PerformanceReviewController controller = new PerformanceReviewController(reviewService,
				mock(PerformancePlanService.class), userRepository, mock(EmployeeRepository.class),
				cycleRepository, mock(ExecutiveFinalRatingService.class), auditLogService,
				mock(RatingDistributionExportService.class));
		MockHttpServletRequest request = new MockHttpServletRequest();

		ResponseStatusException denied = assertThrows(ResponseStatusException.class,
				() -> controller.ratingDistribution(null, new ExtendedModelMap(), () -> "EMP001", request));
		assertEquals(HttpStatus.FORBIDDEN, denied.getStatusCode());

		ExtendedModelMap model = new ExtendedModelMap();
		assertEquals("performancereview/rating-distribution",
				controller.ratingDistribution(null, model, () -> "HR001", request));
		assertEquals(2L, model.getAttribute("releasedRatingCount"));
		assertEquals("performancereview/rating-distribution",
				controller.ratingDistribution(null, new ExtendedModelMap(), () -> "CEO001", request));
		ExtendedModelMap cycleModel = new ExtendedModelMap();
		controller.ratingDistribution(2026L, cycleModel, () -> "HR001", request);
		assertEquals(2026L, cycleModel.getAttribute("selectedCycleId"));
		assertEquals(3L, cycleModel.getAttribute("releasedRatingCount"));
		assertEquals("Annual Cycle (2026)", cycleModel.getAttribute("appliedCycleFilter"));

		ResponseStatusException missingCycle = assertThrows(ResponseStatusException.class,
				() -> controller.ratingDistribution(999L, new ExtendedModelMap(), () -> "HR001", request));
		assertEquals(HttpStatus.NOT_FOUND, missingCycle.getStatusCode());
		verify(reviewService, times(2)).getReleasedRatingDistribution(null);
		verify(reviewService).getReleasedRatingDistribution(2026L);
		verify(auditLogService, times(3)).createAuditLog(any(AuditLogDTO.class));
	}

	@Test
	void excelExportPreservesSelectedCycleAndAuditsTheExport() throws Exception {
		PerformanceReviewService reviewService = mock(PerformanceReviewService.class);
		UserRepository userRepository = mock(UserRepository.class);
		User hrAdmin = userWithRole("HR_ADMIN");
		hrAdmin.setId(42L);
		when(userRepository.findByUsername("HR001")).thenReturn(Optional.of(hrAdmin));
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setCycleName("Annual Cycle");
		cycle.setPerformanceYear(2026);
		PerformanceCycleRepository cycleRepository = mock(PerformanceCycleRepository.class);
		when(cycleRepository.findById(2026L)).thenReturn(Optional.of(cycle));
		when(reviewService.getReleasedRatingDistribution(2026L))
				.thenReturn(List.of(new RatingDistributionDTO(4, 3, 100.0)));
		RatingDistributionExportService exportService = mock(RatingDistributionExportService.class);
		byte[] file = { 1, 2, 3 };
		when(exportService.createExcel(any())).thenReturn(file);
		AuditLogService auditLogService = mock(AuditLogService.class);
		PerformanceReviewController controller = new PerformanceReviewController(reviewService,
				mock(PerformancePlanService.class), userRepository, mock(EmployeeRepository.class),
				cycleRepository, mock(ExecutiveFinalRatingService.class), auditLogService, exportService);
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addHeader("User-Agent", "test-agent");

		var response = controller.exportRatingDistributionExcel(2026L, () -> "HR001", request);

		assertEquals(file, response.getBody());
		org.junit.jupiter.api.Assertions.assertTrue(response.getHeaders()
				.getFirst(HttpHeaders.CONTENT_DISPOSITION)
				.contains("released-rating-distribution-cycle-2026.xlsx"));
		verify(reviewService).getReleasedRatingDistribution(2026L);
		var auditCaptor = org.mockito.ArgumentCaptor.forClass(AuditLogDTO.class);
		verify(auditLogService).createAuditLog(auditCaptor.capture());
		assertEquals(AuditActionType.EXPORTED, auditCaptor.getValue().getActionType());
		assertEquals(AuditEntityType.ANALYTICS_REPORT, auditCaptor.getValue().getEntityType());
		assertEquals(2026L, auditCaptor.getValue().getEntityId());
		assertEquals("EXCEL", auditCaptor.getValue().getNewValue());
		assertEquals(42L, auditCaptor.getValue().getUserId());
		assertEquals("test-agent", auditCaptor.getValue().getUserAgent());
		assertEquals("EXCEL", auditCaptor.getValue().getDetails().split("format=")[1].split(";")[0]);
	}

	@Test
	void ratingDistributionExportIsForbiddenForEmployees() {
		PerformanceReviewService reviewService = mock(PerformanceReviewService.class);
		UserRepository userRepository = mock(UserRepository.class);
		when(userRepository.findByUsername("EMP001")).thenReturn(Optional.of(new User()));
		PerformanceReviewController controller = new PerformanceReviewController(reviewService,
				mock(PerformancePlanService.class), userRepository, mock(EmployeeRepository.class),
				mock(PerformanceCycleRepository.class), mock(ExecutiveFinalRatingService.class),
				mock(AuditLogService.class), mock(RatingDistributionExportService.class));
		HttpServletRequest request = new MockHttpServletRequest();

		ResponseStatusException denied = assertThrows(ResponseStatusException.class,
				() -> controller.exportRatingDistributionPdf(null, () -> "EMP001", request));

		assertEquals(HttpStatus.FORBIDDEN, denied.getStatusCode());
	}

	private User userWithRole(String roleName) {
		User user = new User();
		Role role = new Role();
		role.setRoleName(roleName);
		user.addRole(role);
		return user;
	}
}
