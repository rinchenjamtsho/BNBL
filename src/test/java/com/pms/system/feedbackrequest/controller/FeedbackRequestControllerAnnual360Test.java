package com.pms.system.feedbackrequest.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;

import java.security.Principal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.pms.system.feedback.service.Feedback360ReportService;
import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.pms.dto.Feedback360ReportDTO;
import com.pms.system.pms.dto.Feedback360SummaryDTO;
import com.pms.system.pms.dto.FeedbackCycleDTO;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.menu.service.RoleMenuPermissionService;

class FeedbackRequestControllerAnnual360Test {

	@Test
	void servesOnlyApprovedSummariesForTheSignedInEmployeeAndDirectReports() {
		FeedbackRequestService requestService = mock(FeedbackRequestService.class);
		Feedback360ReportService reportService = mock(Feedback360ReportService.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		FeedbackRequestController controller = new FeedbackRequestController(requestService, reportService,
				employeeRepository, userRepository, mock(RoleMenuPermissionService.class));
		User user = new User();
		user.setEmailAddress("manager@example.com");
		Employee manager = new Employee();
		manager.setId(1L);
		Employee directReport = new Employee();
		directReport.setId(2L);
		FeedbackCycleDTO cycle = new FeedbackCycleDTO();
		cycle.setId(20L);
		cycle.setStatus("RESULTS_APPROVED");
		FeedbackCycleDTO openCycle = new FeedbackCycleDTO();
		openCycle.setId(21L);
		openCycle.setStatus("OPEN");
		FeedbackRequestDTO managerRequest = completedRequest(100L, 1L);
		FeedbackRequestDTO reportRequest = completedRequest(200L, 2L);
		FeedbackRequestDTO openRequest = completedRequest(300L, 1L);
		openRequest.setContextId(21L);
		Feedback360SummaryDTO managerSummary = new Feedback360SummaryDTO();
		Feedback360SummaryDTO reportSummary = new Feedback360SummaryDTO();
		when(userRepository.findByUsername("manager")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("manager@example.com")).thenReturn(List.of(manager));
		when(employeeRepository.findByManagerId(1L)).thenReturn(List.of(directReport));
		when(requestService.getAnnual360Cycles()).thenReturn(List.of(cycle, openCycle));
		when(requestService.isAnnual360ResultsApproved("PERFORMANCE_CYCLE", 20L)).thenReturn(true);
		when(requestService.isAnnual360ResultsApproved("PERFORMANCE_CYCLE", 21L)).thenReturn(false);
		when(requestService.getByEmployeeId(1L)).thenReturn(List.of(managerRequest, openRequest));
		when(requestService.getByEmployeeId(2L)).thenReturn(List.of(reportRequest));
		when(reportService.getApprovedSummary(100L, 1L)).thenReturn(managerSummary);
		when(reportService.getApprovedSummary(200L, 2L)).thenReturn(reportSummary);

		ExtendedModelMap model = new ExtendedModelMap();

		assertEquals("feedbackrequest/feedback-360-summary",
				controller.showMyAnnual360Summary(model, () -> "manager"));
		assertEquals(List.of(managerSummary, reportSummary), model.getAttribute("summaries"));
		assertEquals(true, model.getAttribute("isSupervisor"));
		verify(reportService, never()).getApprovedSummary(300L, 1L);
	}

	@Test
	void deniesSummaryAccessWithoutALinkedEmployeeProfile() {
		FeedbackRequestService requestService = mock(FeedbackRequestService.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		FeedbackRequestController controller = new FeedbackRequestController(requestService,
				mock(Feedback360ReportService.class), employeeRepository, userRepository,
				mock(RoleMenuPermissionService.class));
		User user = new User();
		user.setEmailAddress("unlinked@example.com");
		when(userRepository.findByUsername("unlinked")).thenReturn(Optional.of(user));
		when(employeeRepository.findAllByEmailIgnoreCase("unlinked@example.com")).thenReturn(List.of());
		when(employeeRepository.findByEmployeeCodeIgnoreCase("unlinked")).thenReturn(Optional.empty());

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> controller.showMyAnnual360Summary(new ExtendedModelMap(), () -> "unlinked"));

		assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
	}

	@Test
	void assignmentFailureUsesPopupErrorFlashAttribute() {
		FeedbackRequestService requestService = mock(FeedbackRequestService.class);
		RoleMenuPermissionService roleMenuPermissionService = mock(RoleMenuPermissionService.class);
		FeedbackRequestController controller = new FeedbackRequestController(requestService,
				mock(Feedback360ReportService.class), mock(EmployeeRepository.class),
				mock(UserRepository.class), roleMenuPermissionService);
		when(roleMenuPermissionService.hasPermission(anyString(), anyString(), anyString())).thenReturn(true);
		when(requestService.assignAnnual360ForCycle(4L, "chief-hr"))
				.thenThrow(new IllegalStateException("Cycle is not ready."));
		RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();

		assertEquals("redirect:/feedback-requests/annual-360?cycleId=4",
				controller.assignAnnual360(4L, () -> "chief-hr", redirectAttributes));

		assertTrue(redirectAttributes.getFlashAttributes().containsKey("errorMessage"));
		assertEquals("Cycle is not ready.", redirectAttributes.getFlashAttributes().get("errorMessage"));
	}

	@Test
	void separatesCycleSetupFromAppraiseeProgressAndIndividualResults() {
		FeedbackRequestService requestService = mock(FeedbackRequestService.class);
		Feedback360ReportService reportService = mock(Feedback360ReportService.class);
		UserRepository userRepository = mock(UserRepository.class);
		RoleMenuPermissionService roleMenuPermissionService = mock(RoleMenuPermissionService.class);
		FeedbackRequestController controller = new FeedbackRequestController(requestService, reportService,
				mock(EmployeeRepository.class), userRepository, roleMenuPermissionService);
		Principal chiefHr = () -> "chief-hr";
		when(roleMenuPermissionService.hasPermission(anyString(), anyString(), anyString())).thenReturn(true);

		FeedbackCycleDTO cycle = new FeedbackCycleDTO();
		cycle.setId(1L);
		cycle.setStatus("OPEN");
		FeedbackRequestDTO assignment = new FeedbackRequestDTO();
		assignment.setId(57L);
		assignment.setEmployeeId(20L);
		assignment.setContextType("PERFORMANCE_CYCLE");
		assignment.setContextId(1L);
		assignment.setStatus("NOMINATIONS");
		assignment.setResponsesReceived(2);
		when(requestService.getAnnual360Cycles()).thenReturn(List.of(cycle));

		ExtendedModelMap managementModel = new ExtendedModelMap();
		assertEquals("feedbackrequest/feedback-360-cycle",
				controller.showAnnual360Dashboard(null, managementModel, chiefHr));
		verify(requestService, never()).getByFeedbackType("360");
		verify(reportService, never()).getDetailedReport(57L);

		when(requestService.getByFeedbackType("360")).thenReturn(List.of(assignment));
		when(requestService.getFeedbackRequestById(57L)).thenReturn(assignment);

		ExtendedModelMap model = new ExtendedModelMap();
		assertEquals("feedbackrequest/feedback-360-progress",
				controller.showAnnual360ResultsWithoutAssignment(1L, model, chiefHr));

		@SuppressWarnings("unchecked")
		List<FeedbackRequestDTO> cycleRequests = (List<FeedbackRequestDTO>) model.getAttribute("cycleRequests");
		assertEquals(List.of(assignment), cycleRequests);
		verify(reportService, never()).getDetailedReport(57L);

		ExtendedModelMap resultsModel = new ExtendedModelMap();
		Feedback360ReportDTO report = new Feedback360ReportDTO();
		when(reportService.getDetailedReport(57L)).thenReturn(report);
		assertEquals("feedbackrequest/feedback-360-results",
				controller.showAnnual360Results(57L, resultsModel, chiefHr));
		assertEquals(report, resultsModel.getAttribute("report"));
		assertEquals(1L, resultsModel.getAttribute("cycleId"));
	}

	private FeedbackRequestDTO completedRequest(Long id, Long employeeId) {
		FeedbackRequestDTO request = new FeedbackRequestDTO();
		request.setId(id);
		request.setEmployeeId(employeeId);
		request.setFeedbackType("360");
		request.setContextType("PERFORMANCE_CYCLE");
		request.setContextId(20L);
		request.setStatus("COMPLETED");
		return request;
	}
}
