package com.pms.system.feedbackrequest.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.security.Principal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import com.pms.system.feedback.service.Feedback360ReportService;
import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.pms.dto.Feedback360ReportDTO;
import com.pms.system.pms.dto.FeedbackCycleDTO;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;
import com.pms.system.employee.repository.EmployeeRepository;

class FeedbackRequestControllerAnnual360Test {

	@Test
	void separatesCycleSetupFromAppraiseeProgressAndRatings() {
		FeedbackRequestService requestService = mock(FeedbackRequestService.class);
		Feedback360ReportService reportService = mock(Feedback360ReportService.class);
		UserRepository userRepository = mock(UserRepository.class);
		FeedbackRequestController controller = new FeedbackRequestController(requestService, reportService,
				mock(EmployeeRepository.class), userRepository);
		Principal chiefHr = () -> "chief-hr";
		User user = new User();
		Role role = new Role();
		role.setRoleName("CHIEF_HR");
		user.addRole(role);

		FeedbackCycleDTO cycle = new FeedbackCycleDTO();
		cycle.setId(1L);
		cycle.setStatus("OPEN");
		FeedbackRequestDTO assignment = new FeedbackRequestDTO();
		assignment.setId(57L);
		assignment.setEmployeeId(20L);
		assignment.setContextType("FEEDBACK_CYCLE");
		assignment.setContextId(1L);
		assignment.setStatus("PENDING");
		assignment.setResponsesReceived(2);
		Feedback360ReportDTO.AppraiseeResult appraiseeRating = new Feedback360ReportDTO.AppraiseeResult();
		appraiseeRating.setEmployeeId(20L);
		appraiseeRating.setPmsRating(3.5);
		Feedback360ReportDTO.AppraiseeResult pendingRating = new Feedback360ReportDTO.AppraiseeResult();
		pendingRating.setEmployeeId(21L);
		Feedback360ReportDTO report = new Feedback360ReportDTO();
		report.setAppraisees(List.of(appraiseeRating, pendingRating));

		when(userRepository.findByUsername("chief-hr")).thenReturn(Optional.of(user));
		when(requestService.getAnnual360Cycles()).thenReturn(List.of(cycle));

		ExtendedModelMap managementModel = new ExtendedModelMap();
		assertEquals("feedbackrequest/feedback-360-cycle",
				controller.showAnnual360Dashboard(null, managementModel, chiefHr));
		verify(requestService, never()).getByFeedbackType("360");
		verify(reportService, never()).getReport(57L);

		when(requestService.getByFeedbackType("360")).thenReturn(List.of(assignment));
		when(reportService.getReport(57L)).thenReturn(report);
		when(requestService.getFeedbackRequestById(57L)).thenReturn(assignment);

		ExtendedModelMap model = new ExtendedModelMap();
		assertEquals("feedbackrequest/feedback-360-progress",
				controller.showAnnual360ResultsWithoutAssignment(1L, model, chiefHr));

		@SuppressWarnings("unchecked")
		List<FeedbackRequestDTO> cycleRequests = (List<FeedbackRequestDTO>) model.getAttribute("cycleRequests");
		assertEquals(3.5, cycleRequests.get(0).getPmsRating());
		verify(reportService).getReport(57L);

		ExtendedModelMap resultsModel = new ExtendedModelMap();
		assertEquals("feedbackrequest/feedback-360-results",
				controller.showAnnual360Results(57L, resultsModel, chiefHr));
		assertEquals(report, resultsModel.getAttribute("report"));
		assertEquals(1L, resultsModel.getAttribute("cycleId"));
	}
}
