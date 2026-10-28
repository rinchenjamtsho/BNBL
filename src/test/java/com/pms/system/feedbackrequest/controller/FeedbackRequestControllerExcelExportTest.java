package com.pms.system.feedbackrequest.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.Principal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.feedback.service.Feedback360ReportService;
import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.pms.dto.Feedback360ReportDTO;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;
import com.pms.system.employee.repository.EmployeeRepository;

class FeedbackRequestControllerExcelExportTest {

	@Test
	void resultsLandingShowsTheProgressTableWhenRequestIdIsNotProvided() {
		UserRepository userRepository = mock(UserRepository.class);
		FeedbackRequestService requestService = mock(FeedbackRequestService.class);
		Feedback360ReportService reportService = mock(Feedback360ReportService.class);
		FeedbackRequestController controller = new FeedbackRequestController(
				requestService, reportService,
				mock(EmployeeRepository.class), userRepository);
		User approver = new User();
		Role role = new Role();
		role.setRoleName("APPROVER");
		approver.addRole(role);
		when(userRepository.findByUsername("approver")).thenReturn(Optional.of(approver));
		when(requestService.getAnnual360Cycles()).thenReturn(List.of());
		assertEquals("feedbackrequest/feedback-360-progress",
				controller.showAnnual360ResultsWithoutAssignment(null, new org.springframework.ui.ExtendedModelMap(),
						() -> "approver"));
		FeedbackRequestDTO assignment = new FeedbackRequestDTO();
		assignment.setContextId(1L);
		when(requestService.getFeedbackRequestById(57L)).thenReturn(assignment);
		when(reportService.getReport(57L)).thenReturn(new Feedback360ReportDTO());
		assertEquals("feedbackrequest/feedback-360-results",
				controller.showAnnual360Results(57L, new org.springframework.ui.ExtendedModelMap(), () -> "approver"));
	}

	@Test
	void restrictsAggregateResultsPageToHrAdministrators() {
		UserRepository userRepository = mock(UserRepository.class);
		FeedbackRequestController controller = new FeedbackRequestController(
				mock(FeedbackRequestService.class), mock(Feedback360ReportService.class),
				mock(EmployeeRepository.class), userRepository);
		var employee = new UsernamePasswordAuthenticationToken("employee", "password",
				List.of(new SimpleGrantedAuthority("ROLE_EMPLOYEE")));

		ResponseStatusException exception = assertThrows(ResponseStatusException.class,
				() -> controller.showAnnual360Results(44L, new org.springframework.ui.ExtendedModelMap(), employee));

		assertEquals(org.springframework.http.HttpStatus.FORBIDDEN, exception.getStatusCode());
	}

	@Test
	void exportsCycleResultsAsAnExcelWorkbook() throws IOException {
		FeedbackRequestService feedbackRequestService = mock(FeedbackRequestService.class);
		Feedback360ReportService reportService = mock(Feedback360ReportService.class);
		UserRepository userRepository = mock(UserRepository.class);
		FeedbackRequestController controller = new FeedbackRequestController(feedbackRequestService, reportService,
				mock(EmployeeRepository.class), userRepository);
		Feedback360ReportDTO report = sampleReport();
		when(reportService.getReport(44L)).thenReturn(report);
		User hr = new User();
		Role role = new Role();
		role.setRoleName("HR_ADMIN");
		hr.addRole(role);
		when(userRepository.findByUsername("hr")).thenReturn(Optional.of(hr));
		Principal administrator = () -> "hr";

		var response = controller.exportAnnual360ResultsExcel(44L, administrator);

		assertEquals(MediaType.parseMediaType(
				"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"), response.getHeaders().getContentType());
		assertNotNull(response.getBody());
		try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getBody()))) {
			var sheet = workbook.getSheet("360 Feedback");
			assertEquals("Cycle", sheet.getRow(0).getCell(0).getStringCellValue());
			assertEquals("Question", sheet.getRow(1).getCell(6).getStringCellValue());
			assertEquals(12.0, sheet.getRow(1).getCell(8).getNumericCellValue());
			assertEquals("Evaluator 1: 12", sheet.getRow(1).getCell(15).getStringCellValue());
		}
	}

	@Test
	void exportsIndividualEvaluatorScoresToCsv() {
		FeedbackRequestService feedbackRequestService = mock(FeedbackRequestService.class);
		Feedback360ReportService reportService = mock(Feedback360ReportService.class);
		UserRepository userRepository = mock(UserRepository.class);
		FeedbackRequestController controller = new FeedbackRequestController(feedbackRequestService, reportService,
				mock(EmployeeRepository.class), userRepository);
		when(reportService.getReport(44L)).thenReturn(sampleReport());
		User hr = new User();
		Role role = new Role();
		role.setRoleName("HR_ADMIN");
		hr.addRole(role);
		when(userRepository.findByUsername("hr")).thenReturn(Optional.of(hr));

		var response = controller.exportAnnual360Results(44L, () -> "hr");
		String csv = new String(response.getBody(), StandardCharsets.UTF_8);

		assertTrue(csv.contains("Individual evaluator scores"));
		assertTrue(csv.contains("Evaluator 1: 12"));
	}

	private Feedback360ReportDTO sampleReport() {
		Feedback360ReportDTO.QuestionResult question = new Feedback360ReportDTO.QuestionResult();
		question.setQuestionText("Question");
		question.setCategory("Leadership");
		question.setPercentile35(4.0);
		question.setPercentile50(7.0);
		question.setPercentile75(9.0);
		question.setPercentile100(12.0);

		Feedback360ReportDTO.QuestionScore externalScore = new Feedback360ReportDTO.QuestionScore();
		externalScore.setAverageScore(12.0);
		externalScore.setRating(1);
		Feedback360ReportDTO.QuestionScore selfScore = new Feedback360ReportDTO.QuestionScore();
		selfScore.setAverageScore(7.0);
		Feedback360ReportDTO.AppraiseeResult appraisee = new Feedback360ReportDTO.AppraiseeResult();
		appraisee.setEmployeeName("Appraisee");
		appraisee.setResponseCount(3);
		appraisee.setSelfResponseCount(1);
		appraisee.setSelfAverageScore(7.0);
		appraisee.setPmsRating(1.0);
		appraisee.setQuestionScores(List.of(externalScore));
		appraisee.setSelfQuestionScores(List.of(selfScore));
		Feedback360ReportDTO.EvaluatorQuestionScore evaluatorQuestionScore =
				new Feedback360ReportDTO.EvaluatorQuestionScore();
		evaluatorQuestionScore.setQuestionId(1L);
		evaluatorQuestionScore.setScore(12);
		Feedback360ReportDTO.EvaluatorResult evaluator = new Feedback360ReportDTO.EvaluatorResult();
		evaluator.setLabel("Evaluator 1");
		evaluator.setQuestionScores(List.of(evaluatorQuestionScore));
		appraisee.setEvaluatorScores(List.of(evaluator));

		Feedback360ReportDTO report = new Feedback360ReportDTO();
		report.setCycleName("2026");
		report.setQuestions(List.of(question));
		report.setAppraisees(List.of(appraisee));
		return report;
	}
}
