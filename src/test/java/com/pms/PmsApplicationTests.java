package com.pms;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.web.servlet.View;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;

import com.pms.system.dashboard.service.DashboardService;
import com.pms.system.reports.service.PmsReportService;
import com.pms.system.enums.ReviewStatus;
import com.pms.system.enums.ReviewType;
import com.pms.system.enums.AppraisalCycleType;
import com.pms.system.pms.dto.PerformanceReviewDTO;
import com.pms.system.pms.dto.PerformanceCycleAppraisalPeriodDTO;
import com.pms.system.pms.dto.PerformanceCycleDTO;
import com.pms.system.pms.dto.RatingDistributionDTO;
import com.pms.system.pms.dto.RatingConvergenceHistoryDTO;
import com.pms.system.pms.dto.Feedback360SummaryDTO;
import com.pms.system.pms.dto.FeedbackCycleDTO;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.pms.dto.BscPerspectiveDTO;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.dto.ExecutiveFinalRatingDTO;
import com.pms.system.pms.dto.Feedback360FinalReportDTO;
import com.pms.system.pms.dto.OrgChartDTO;
import com.pms.system.pms.dto.OrganizationDepartmentDTO;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.ErpEmployeeEventRecord;
import com.pms.system.user.dto.RoleFrmBean;
import com.pms.system.user.entity.Role;

@SpringBootTest
class PmsApplicationTests {

	@Autowired
	private TemplateEngine templateEngine;

	@Autowired
	private ThymeleafViewResolver thymeleafViewResolver;

	@Test
	void contextLoads() {
	}

	@Test
	void rendersRoleManagementPages() {
		RoleFrmBean role = new RoleFrmBean();
		role.setRoleId(1L);
		role.setRoleName("PERFORMANCE_MANAGER");
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("role", role);
		context.setVariable("lstRoles", List.of(role));

		String form = templateEngine.process("user/role-form", context);
		String list = templateEngine.process("user/role-list", context);

		assertTrue(form.contains("Add Role"));
		assertTrue(form.contains("/role/addrole"));
		assertTrue(list.contains("PERFORMANCE_MANAGER"));
		assertTrue(list.contains("Application Roles"));
	}

	@Test
	void rendersCycleFormWithOneConfigurableAppraisalPeriodSlot() throws Exception {
		PerformanceCycleDTO cycle = new PerformanceCycleDTO();
		cycle.setCycleType(AppraisalCycleType.QUARTERLY);
		cycle.setAppraisalPeriods(new java.util.ArrayList<>());
		cycle.getAppraisalPeriods().add(new PerformanceCycleAppraisalPeriodDTO());
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		org.springframework.validation.BindingResult bindingResult =
				new org.springframework.validation.BeanPropertyBindingResult(cycle, "cycle");
		request.setAttribute(org.springframework.validation.BindingResult.MODEL_KEY_PREFIX + "cycle", bindingResult);
		View view = thymeleafViewResolver.resolveViewName("performancecycle/performance-cycle-form",
				Locale.getDefault());
		view.render(Map.of("cycle", cycle,
				org.springframework.validation.BindingResult.MODEL_KEY_PREFIX + "cycle", bindingResult),
				request, response);
		String rendered = response.getContentAsString();

		assertTrue(rendered.contains("Period 1 Start Date"));
		assertTrue(rendered.contains("Period 1 End Date"));
		assertTrue(rendered.contains("data-appraisal-period=\"0\""));
		assertTrue(rendered.contains("/js/ButtonSpinnerForAllForm.js"));
		assertTrue(rendered.contains("/js/pms-popup.js"));
	}

	@Test
	void rendersDepartmentGroupedOrganizationChart() {
		OrgChartDTO head = OrgChartDTO.builder()
				.employeeId(1L)
				.employeeCode("EMP001")
				.employeeName("Department Head")
				.designation("Director")
				.department("Finance")
				.initials("DH")
				.build();
		OrgChartDTO employee = OrgChartDTO.builder()
				.employeeId(2L)
				.employeeCode("EMP002")
				.employeeName("Team Member")
				.designation("Analyst")
				.department("Finance")
				.initials("TM")
				.managerId(1L)
				.build();
		OrganizationDepartmentDTO department = new OrganizationDepartmentDTO(
				"Finance", 2, head, List.of(head, employee));
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("departments", List.of("Finance"));
		context.setVariable("employeeCount", 2);
		context.setVariable("departmentCount", 1);
		context.setVariable("departmentHeadCount", 1);
		context.setVariable("departmentGroups", List.of(department));

		String rendered = templateEngine.process("organization/organization-chart", context);

		assertTrue(rendered.contains("Department heads"));
		assertTrue(rendered.contains("Finance"));
		assertTrue(rendered.contains("Department Head"));
		assertTrue(rendered.contains("Team Member"));
		assertTrue(rendered.contains("data-view=\"chart\""));
	}

	@Test
	void rendersGoalSheetPermissionsAsNamedToggleRows() {
		Role role = new Role();
		role.setRoleId(1L);
		role.setRoleName("360_QUESTIONNAIRE_EDITOR");
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("roles", List.of(role));
		context.setVariable("roleDisplayNames", java.util.Map.of(1L, "360 Questionnaire Editor"));
		context.setVariable("roleCodes", java.util.Map.of(1L, "360_QUESTIONNAIRE_EDITOR"));
		context.setVariable("authorizedRoleIds", java.util.Set.of(1L));
		context.setVariable("canManage", true);

		String rendered = templateEngine.process("master/goal-sheet-permission-list", context);

		assertTrue(rendered.contains("360 Questionnaire Editor"));
		assertTrue(rendered.contains("360_QUESTIONNAIRE_EDITOR"));
		assertTrue(rendered.contains("Save changes"));
		assertTrue(rendered.contains("type=\"reset\""));
		assertTrue(rendered.contains("name=\"roleIds\""));
		assertTrue(rendered.contains("checked=\"checked\""));
		assertTrue(rendered.contains("/js/ButtonSpinnerForAllForm.js"));
		assertTrue(rendered.contains("/js/pms-popup.js"));
		assertFalse(rendered.contains("Search roles"));
	}

	@Test
	void rendersRoleScopedReportsAndAnalyticsTemplates() {
		DashboardService.DashboardData dashboard = new DashboardService.DashboardData("individual", "My performance",
				"Employee", "Analyst", LocalDate.now(),
				new DashboardService.Summary(1, 1, 1, 1, 0, 1, 0, 2, 1, 50),
				List.of(new DashboardService.StatusCount("In Progress", 1)),
				List.of(new DashboardService.CycleOption(1L, "2026", 2026)),
				List.of(new DashboardService.CycleStatus(1L, "2026", 2026, "In progress", 1)),
				List.of(new DashboardService.SheetSummary(1L, "S-1", "Goals", "Employee", "Analyst", "Finance",
						"2026", "In Progress", 1, 0, 50, "2026-01-01")),
				List.of(new DashboardService.RatingCount(3.0, "Good", 1)),
				List.of(new DashboardService.CycleTrend(1L, "2026", 50, 3, 1)), 1L,
				new DashboardService.DashboardFilters(1L, null, null, null, null, null, null),
				List.of(new DashboardService.DepartmentOption("FIN", "Finance")),
				List.of(new DashboardService.CategoryOption("Regular", "Regular")), List.of(),
				List.of("IN_PROGRESS"));
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("dashboard", dashboard);
		context.setVariable("generatedAt", "2026-11-17T18:00");
		context.setVariable("generatedBy", "employee");

		String reports = templateEngine.process("reports/reports", context);
		String analytics = templateEngine.process("analytics/analytics", context);
		String performanceDashboard = templateEngine.process("dashboard/dashboard", context);

		assertTrue(reports.contains("Employee Performance Summary"));
		assertTrue(analytics.contains("Rating Distribution"));
		assertTrue(reports.contains("Overdue reviews"));
		assertTrue(analytics.contains("Performance Cycle Status"));
		assertTrue(performanceDashboard.contains("Cycle status"));
	}

	@Test
	void rendersIndividualPmsReportPageWithFiltersAndExports() {
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setId(26L);
		cycle.setCycleName("Annual Performance");
		cycle.setPerformanceYear(2026);
		com.pms.system.pms.entity.Employee employee = new com.pms.system.pms.entity.Employee();
		employee.setId(15L);
		employee.setEmployeeCode("EMP015");
		employee.setEmployeeName("Example Employee");
		employee.setDepartment("Finance");
		PmsReportService.ReportFilters filters = PmsReportService.ReportFilters.empty();
		PmsReportService.ReportData report = new PmsReportService.ReportData("goal-achievement",
				"Goal Achievement Report", List.of("Goal ID", "Goal title"),
				List.of(List.of("G-1", "Improve service")), filters, "BNB");
		PmsReportService.ReportOptions options = new PmsReportService.ReportOptions(List.of(cycle), List.of(2026),
				List.of(employee), List.of(new PmsReportService.FilterOption("FIN", "Finance")),
				List.of(new PmsReportService.FilterOption("FIN-ANALYST", "Analyst")), List.of(), List.of("Customer"));
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("report", report);
		context.setVariable("filters", filters);
		context.setVariable("options", options);
		context.setVariable("reportLinks", List.of(
				new PmsReportService.ReportLink("goal-achievement", "Goal Achievement Report")));
		context.setVariable("generatedAt", "2026-12-08T12:00");
		context.setVariable("generatedBy", "reporter");

		String rendered = templateEngine.process("reports/goal-achievement", context);

		assertTrue(rendered.contains("Goal Achievement Report"));
		assertTrue(rendered.contains("Search / Generate"));
		assertTrue(rendered.contains("Export Excel"));
		assertTrue(rendered.contains("Example Employee"));
		assertTrue(rendered.contains("Improve service"));
		assertTrue(rendered.contains("Compare goal targets with actual results"));
		assertTrue(rendered.contains("Goal status"));
		assertFalse(rendered.contains("Appraisal status"));

		PmsReportService.ReportData topPerformers = new PmsReportService.ReportData("top-performers",
				"Top Performers Report", List.of("Employee", "Rating"), List.of(), filters, "BNB");
		context.setVariable("report", topPerformers);
		String topRendered = templateEngine.process("reports/top-performers", context);
		assertTrue(topRendered.contains("Top Performers Report"));
		assertTrue(topRendered.contains("Rank employees using released appraisal ratings"));
		assertTrue(topRendered.contains("Number of employees (ranked reports)"));
	}

	@Test
	void rendersRatingConvergenceAndHistoryControls() {
		PerformanceReviewDTO review = new PerformanceReviewDTO();
		review.setId(1L);
		review.setPerformancePlanId(10L);
		review.setPerformancePlanTitle("Annual review");
		review.setReviewType(ReviewType.YEAR_END);
		review.setStatus(ReviewStatus.MANAGER_ASSESSMENT_COMPLETED);
		review.setEmployeeId(11L);
		review.setSupervisorId(12L);
		review.setManagerRating(3.5);
		review.setConvergedRating(4.0);
		review.setFinalRatingReleasedAt(java.time.LocalDateTime.now().toString());
		review.setRatingHistory(List.of(new RatingConvergenceHistoryDTO(
				3.75, 3.0, "DIRECTOR001", "Vertical Director", "Calibrated rating.", LocalDate.now().atStartOfDay())));
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("reviews", List.of(review));
		context.setVariable("currentEmployeeId", 12L);
		context.setVariable("currentUserIsAdmin", false);
		context.setVariable("convergenceReviewIds", java.util.Set.of(1L));
		context.setVariable("canReleaseFinalRating", true);
		context.setVariable("canViewExecutiveFinalRating", false);
		context.setVariable("canViewRatingDistribution", false);

		String rendered = templateEngine.process("performancereview/performance-review-list", context);

		assertTrue(rendered.contains("Rating convergence"));
		assertTrue(rendered.contains("Calibrated rating."));
		assertTrue(rendered.contains("3.50"));
		assertTrue(rendered.contains("4</span>"));
	}

	@Test
	void rendersReleasedRatingDistributionChart() {
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setId(2026L);
		cycle.setCycleName("2026 Annual Appraisal");
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("ratingDistribution", List.of(
				new RatingDistributionDTO(1, 2, 66.7),
				new RatingDistributionDTO(2, 1, 33.3),
				new RatingDistributionDTO(3, 0, 0.0),
				new RatingDistributionDTO(4, 0, 0.0),
				new RatingDistributionDTO(5, 0, 0.0)));
		context.setVariable("releasedRatingCount", 3L);
		context.setVariable("cycles", List.of(cycle));
		context.setVariable("selectedCycleId", 2026L);

		String rendered = templateEngine.process("performancereview/rating-distribution", context);

		assertTrue(rendered.contains("Released Rating Distribution"));
		assertTrue(rendered.contains("66.7%"));
		assertTrue(rendered.contains("Rating 5"));
		assertTrue(rendered.contains("2026 Annual Appraisal"));
	}

	@Test
	void rendersErpSynchronizationAuditDetails() {
		ErpEmployeeEventRecord event = new ErpEmployeeEventRecord();
		event.setSourceEventId("evt-1");
		event.setEmployeeCode("E-1");
		event.setEventType("UPDATE");
		event.setProcessingStatus("FAILED");
		event.setAuthenticatedSource("ERPNext");
		event.setChangedFields("department,managerId");
		event.setAcknowledgmentStatus(422);
		event.setPayloadHash("payload-fingerprint");
		event.setResultMessage("Supervisor mapping is invalid.");

		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("events", List.of(event));
		context.setVariable("totalEvents", 1);
		context.setVariable("processedEvents", 0);
		context.setVariable("failedEvents", 1);
		context.setVariable("staleEvents", 0);

		String rendered = templateEngine.process("integration/integration-status", context);

		assertTrue(rendered.contains("Authenticated source"));
		assertTrue(rendered.contains("department,managerId"));
		assertTrue(rendered.contains("422"));
		assertTrue(rendered.contains("payload-fingerprint"));
		assertTrue(rendered.contains("Supervisor mapping is invalid."));
	}

	@Test
	void rendersExecutiveRatingUsingOnlyGoalsheetAndScorecard() {
		ExecutiveFinalRatingDTO row = new ExecutiveFinalRatingDTO(1L, "Plan", "Annual", 2026,
				new java.math.BigDecimal("3.00"), new java.math.BigDecimal("4.00"),
				new java.math.BigDecimal("60.00"), new java.math.BigDecimal("40.00"),
				new java.math.BigDecimal("1.80"), new java.math.BigDecimal("1.60"),
				new java.math.BigDecimal("3.40"),
				true, true, "Final rating saved.");
		String rendered = renderExecutiveFinalRating(row);

		assertFalse(rendered.contains("Weighted 360"));
		assertTrue(rendered.contains("Individual GoalSheet Rating (60%)"));
		assertTrue(rendered.contains("Corporate Scorecard Rating (40%)"));
		assertTrue(rendered.contains("3.00"));
		assertTrue(rendered.contains("4.00"));
		assertTrue(rendered.matches("(?s).*<td class=\"text-end final-score-cell\">\\s*3\\.40\\s*</td>.*"));
		assertTrue(rendered.contains("Print report"));
		assertTrue(rendered.contains("Formula: final rating"));
	}

	@Test
	void rendersUnreleasedExecutiveScoreBreakdown() {
		ExecutiveFinalRatingDTO row = new ExecutiveFinalRatingDTO(1L, "Plan", "Annual", 2026,
				new java.math.BigDecimal("3.00"), new java.math.BigDecimal("4.00"),
				new java.math.BigDecimal("60.00"), new java.math.BigDecimal("40.00"),
				new java.math.BigDecimal("1.80"), new java.math.BigDecimal("1.60"),
				new java.math.BigDecimal("3.40"),
				true, false, "Ready to calculate.");

		String rendered = renderExecutiveFinalRating(row);

		assertTrue(rendered.contains("3.00"));
		assertTrue(rendered.contains("4.00"));
		assertTrue(rendered.matches("(?s).*<td class=\"text-end final-score-cell\">\\s*3\\.40\\s*</td>.*"));
	}

	@Test
	void rendersSeparateExecutiveFinal360RatingPage() {
		Feedback360FinalReportDTO.QuestionResult question = new Feedback360FinalReportDTO.QuestionResult(
				1, "Leadership", "Provides clear direction", new java.math.BigDecimal("8.00"),
				new java.math.BigDecimal("8.50"), new java.math.BigDecimal("82.00"),
				new java.math.BigDecimal("4"), new java.math.BigDecimal("66.67"),
				new java.math.BigDecimal("70.83"), new java.math.BigDecimal("6.10"),
				new java.math.BigDecimal("7.00"), new java.math.BigDecimal("8.50"),
				new java.math.BigDecimal("10.00"), 2, 1, new java.math.BigDecimal("50.00"),
				new java.math.BigDecimal("-0.50"), new java.math.BigDecimal("58.33"),
				new java.math.BigDecimal("70.83"));
		Feedback360FinalReportDTO.CompetencyResult competency =
				new Feedback360FinalReportDTO.CompetencyResult("Leadership",
						new java.math.BigDecimal("8.00"), new java.math.BigDecimal("8.50"),
						new java.math.BigDecimal("82.00"), new java.math.BigDecimal("66.67"),
						new java.math.BigDecimal("70.83"));
		Feedback360FinalReportDTO report = new Feedback360FinalReportDTO("Annual 2026", 2026, "Director",
				"Director", "Executive Office", "SR2026-01", true, new java.math.BigDecimal("3.00"),
				"Calculated from 1 assessment question.",
				List.of(question),
				List.of(competency),
				List.of(new Feedback360FinalReportDTO.QuestionInsight(1, "Leadership",
						"Provides clear direction", new java.math.BigDecimal("8.50"),
						new java.math.BigDecimal("8.50"))),
				List.of(new Feedback360FinalReportDTO.QuestionInsight(2, "Leadership",
						"Builds alignment", new java.math.BigDecimal("4.00"),
						new java.math.BigDecimal("7.00"))),
				"", "", 100L, 3, new java.math.BigDecimal("35"), new java.math.BigDecimal("50"),
				new java.math.BigDecimal("75"), new Feedback360FinalReportDTO.ScoreMapping(
						new java.math.BigDecimal("12"), new java.math.BigDecimal("7"),
						new java.math.BigDecimal("4"), new java.math.BigDecimal("2"),
						java.math.BigDecimal.ZERO));
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("final360Reports", List.of(report));

		String rendered = templateEngine.process("performancereview/executive-final-360-rating", context);

		assertTrue(rendered.contains("My Final 360 Rating"));
		assertTrue(rendered.contains("3.00 / 4"));
		assertTrue(rendered.contains("Provides clear direction"));
		assertTrue(rendered.contains("8.50"));
		assertTrue(rendered.contains("Percentiles and quartile ratings"));
		assertTrue(rendered.contains("P35"));
		assertTrue(rendered.contains("P100"));
		assertTrue(rendered.contains("Distinguishing strengths"));
		assertTrue(rendered.contains("Development opportunities"));
		assertTrue(rendered.contains("Stakeholder Engagement"));
		assertFalse(rendered.contains("Corporate Scorecard"));
	}

	private String renderExecutiveFinalRating(ExecutiveFinalRatingDTO row) {
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("finalRatings", List.of(row));
		return templateEngine.process("performancereview/executive-final-rating", context);
	}

	@Test
	void rendersApproved360SummaryWithoutEvaluatorDetails() {
		Feedback360SummaryDTO.QuestionSummary question = new Feedback360SummaryDTO.QuestionSummary();
		question.setCategory("Leadership");
		question.setQuestionText("Provides clear direction");
		question.setAverageScore(new java.math.BigDecimal("8.50"));
		question.setQuartileRating(new java.math.BigDecimal("3"));
		Feedback360SummaryDTO summary = new Feedback360SummaryDTO();
		summary.setEmployeeName("Employee");
		summary.setCycleName("Annual 360 (2026)");
		summary.setFinalScore(new java.math.BigDecimal("3.00"));
		summary.setSummaryNarrative("Approved aggregate score.");
		summary.setCategorySummaryReleased(true);
		summary.setQuestionSummaries(List.of(question));

		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("summaries", List.of(summary));
		context.setVariable("isSupervisor", true);

		String rendered = templateEngine.process("feedbackrequest/feedback-360-summary", context);

		assertTrue(rendered.contains("Approved 360 Feedback Summary"));
		assertTrue(rendered.contains("Provides clear direction"));
		assertTrue(rendered.contains("3.00"));
		assertTrue(rendered.contains("Individual evaluator responses and comments remain confidential."));
	}

	@Test
	void rendersMyFeedbackWithPopupAndProcessingFeedback() {
		FeedbackRequestDTO requestDTO = new FeedbackRequestDTO();
		requestDTO.setId(1L);
		requestDTO.setRequestCode("REQ-1");
		requestDTO.setStatus("PENDING");
		requestDTO.setFeedbackType("360");

		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("feedbackList", List.of());
		context.setVariable("assignedRequests", List.of(requestDTO));
		context.setVariable("successMessage", "Feedback created successfully.");

		String rendered = templateEngine.process("feedback/my-feedback", context);

		assertTrue(rendered.contains("Feedback created successfully."));
		assertTrue(rendered.contains("data-processing-link"));
		assertTrue(rendered.contains("href=\"/feedback/request/1\""));
		assertTrue(rendered.contains("/js/NavigationLinkProcessing.js"));
		assertTrue(rendered.contains("/js/pms-popup.js"));
	}

	@Test
	void rendersOpenNotificationAsReadAndOpenAction() {
		NotificationDTO notification = new NotificationDTO();
		notification.setId(5L);
		notification.setSubject("Feedback request");
		notification.setMessage("You have a new request.");
		notification.setLink("/feedback/my");
		notification.setIsRead(false);

		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("hasEmployeeProfile", true);
		context.setVariable("notifications", List.of(notification));
		context.setVariable("unreadNotificationCount", 1L);

		String rendered = templateEngine.process("notification/my-notifications", context);

		assertTrue(rendered.contains("action=\"/notifications/my/5/open\""));
		assertTrue(rendered.contains("Mark read"));
		assertTrue(rendered.contains("/js/ButtonSpinnerForAllForm.js"));
		assertTrue(rendered.contains("pms-notification-count"));

		context.setVariable("notificationTarget", "/feedback/my");
		String openRedirect = templateEngine.process("notification/open-notification", context);
		assertTrue(openRedirect.contains("window.location.replace(notificationTarget)"));
		assertTrue(openRedirect.contains("/feedback/my"));
		assertTrue(openRedirect.contains("pms-notification-count"));
	}

	@Test
	void rendersUnreadCountOnlyOnMyNotificationsSidebarItem() {
		Map<String, Object> myNotifications = new java.util.HashMap<>();
		myNotifications.put("id", 2L);
		myNotifications.put("menuName", "My Notifications");
		myNotifications.put("displayName", "My Notifications");
		myNotifications.put("icon", "bi-bell");
		myNotifications.put("menuUrl", "/notifications/my");
		myNotifications.put("count", null);
		myNotifications.put("children", List.of());
		Map<String, Object> notificationSettings = new java.util.HashMap<>();
		notificationSettings.put("id", 3L);
		notificationSettings.put("menuName", "Notification Settings");
		notificationSettings.put("displayName", "Notification Settings");
		notificationSettings.put("icon", "bi-gear");
		notificationSettings.put("menuUrl", "/notification-settings");
		notificationSettings.put("count", null);
		notificationSettings.put("children", List.of());
		Map<String, Object> notificationsMenu = new java.util.HashMap<>();
		notificationsMenu.put("id", 1L);
		notificationsMenu.put("menuName", "Notifications");
		notificationsMenu.put("displayName", "Notifications");
		notificationsMenu.put("icon", "bi-bell");
		notificationsMenu.put("count", null);
		notificationsMenu.put("children", List.of(myNotifications, notificationSettings));

		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("navigationGroups", List.of(Map.of("label", "Insights", "items", List.of(notificationsMenu))));
		context.setVariable("unreadNotificationCount", 17L);

		String rendered = templateEngine.process("fragments/sidebar", context);

		assertTrue(rendered.split("notification-unread-count", -1).length - 1 == 1);
		assertTrue(rendered.indexOf("notification-unread-count") > rendered.indexOf("My Notifications"));
		assertTrue(rendered.indexOf("notification-unread-count") < rendered.indexOf("Notification Settings"));
	}

	@Test
	void rendersAnnual360ActionsFromRoleMenuPermissions() {
		FeedbackCycleDTO cycle = new FeedbackCycleDTO();
		cycle.setId(1L);
		cycle.setCycleName("Annual feedback");
		cycle.setCycleYear(2026);
		cycle.setStatus("OPEN");
		cycle.setPerformanceCycleStatus("OPEN");

		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("cycles", List.of(cycle));
		context.setVariable("selectedCycle", cycle);
		context.setVariable("selectedCycleId", 1L);
		context.setVariable("canCreate360", false);
		context.setVariable("canEdit360", false);
		context.setVariable("canSubmit360", false);
		context.setVariable("canApprove360", false);
		context.setVariable("canEdit360Nominations", false);
		FeedbackRequestDTO progressRequest = new FeedbackRequestDTO();
		progressRequest.setId(7L);
		progressRequest.setRequestCode("2026-007");
		progressRequest.setEmployeeName("Test Appraisee");
		progressRequest.setAssignedReviewerCount(3);
		progressRequest.setResponsesReceived(2);
		progressRequest.setSelfAssessmentSubmitted(false);
		progressRequest.setStatus("OPEN");
		progressRequest.setCompletionStatus("IN_PROGRESS");
		context.setVariable("cycleRequests", List.of(progressRequest));
		context.setVariable("successMessage", "Cycle updated successfully.");

		String readOnlyPage = templateEngine.process("feedbackrequest/feedback-360-cycle", context);
		assertFalse(readOnlyPage.contains("Close cycle"));
		assertTrue(readOnlyPage.contains("/js/pms-popup.js"));
		assertTrue(readOnlyPage.contains("Cycle updated successfully."));

		String progressPage = templateEngine.process("feedbackrequest/feedback-360-progress", context);
		assertTrue(progressPage.contains("Choose feedback cycle"));
		assertTrue(progressPage.contains("data-processing-link"));
		assertTrue(progressPage.contains("/js/NavigationLinkProcessing.js"));
		assertTrue(progressPage.contains("/js/pms-popup.js"));

		context.setVariable("canSubmit360", true);
		String editablePage = templateEngine.process("feedbackrequest/feedback-360-cycle", context);
		assertTrue(editablePage.contains("Close cycle"));
	}

	@Test
	void rendersQuestionnaireListWithPopupAndProcessingFeedback() {
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("questions", List.of());
		context.setVariable("canCreateQuestion", true);
		context.setVariable("canEditQuestion", true);
		context.setVariable("successMessage", "Question saved.");

		String rendered = templateEngine.process("feedbackrequest/feedback-question-list", context);

		assertTrue(rendered.contains("Question saved."));
		assertTrue(rendered.contains("data-processing-link"));
		assertTrue(rendered.contains("/js/NavigationLinkProcessing.js"));
		assertTrue(rendered.contains("/js/pms-popup.js"));
	}

	@Test
	void rendersConfiguredExecutiveFinalRatingWeights() {
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("finalRatings", List.of());
		context.setVariable("canViewFinal360Rating", false);
		context.setVariable("individualWeightPercent", new BigDecimal("72.5"));
		context.setVariable("corporateWeightPercent", new BigDecimal("27.5"));
		context.setVariable("canEditConfiguration", true);

		String rendered = templateEngine.process("performancereview/executive-final-rating", context);

		assertTrue(rendered.contains("Individual GoalSheet Rating (72.5%)"));
		assertTrue(rendered.contains("Corporate Scorecard Rating (27.5%)"));
		assertTrue(rendered.contains("Default weights are 72.5% and 27.5%"));

		String configuration = templateEngine.process("systemconfig/executive-appraisal-weights", context);
		assertTrue(configuration.contains("Executive final-rating weights"));
		assertTrue(configuration.contains("Chief Executive Officer"));
		assertTrue(configuration.contains("How the final rating is split"));
		assertTrue(configuration.contains("value=\"72.5\""));
		assertTrue(configuration.contains("value=\"27.5\""));
		assertTrue(configuration.contains("/js/ButtonSpinnerForAllForm.js"));
		assertTrue(configuration.contains("/js/pms-popup.js"));
	}

	@Test
	void rendersRatingScaleListWithSharedListLayout() {
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("ratingScales", List.of());
		context.setVariable("usedRatingScaleIds", Set.of());

		String rendered = templateEngine.process("ratingscale/rating-scale-list", context);

		assertTrue(rendered.contains("rating-scale-list-page"));
		assertTrue(rendered.contains("class=\"table-card-title\">Rating Scales</h2>"));
		assertTrue(rendered.contains("Add Rating Scale"));
		assertTrue(rendered.contains("No rating scales found."));
		assertTrue(rendered.contains("data-processing-link"));
		assertTrue(rendered.contains("/js/NavigationLinkProcessing.js"));
		assertTrue(rendered.contains("/js/pms-popup.js"));

		context.setVariable("perspective", new BscPerspectiveDTO());
		String form = templateEngine.process("bsc/bsc-perspective-form", context);
		assertTrue(form.contains("/js/pms-popup.js"));
		assertTrue(form.contains("/js/ButtonSpinnerForAllForm.js"));
	}

	@Test
	void rendersPerformanceCycleListWithPopupAndProcessingFeedback() {
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("cycles", List.of());

		String rendered = templateEngine.process("performancecycle/performance-cycle-list", context);

		assertTrue(rendered.contains("data-processing-link"));
		assertTrue(rendered.contains("/js/NavigationLinkProcessing.js"));
		assertTrue(rendered.contains("/js/pms-popup.js"));
	}

	@Test
	void rendersGoalSheetListWithPopupAndProcessingFeedback() {
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("goalSheets", List.of());
		context.setVariable("canCreateGoalSheet", true);
		context.setVariable("canManageGoalSheetPermissions", false);
		context.setVariable("editableGoalSheetIds", Set.of());

		String rendered = templateEngine.process("goalsheet/goal-sheet-list", context);

		assertTrue(rendered.contains("data-processing-link"));
		assertTrue(rendered.contains("/js/NavigationLinkProcessing.js"));
		assertTrue(rendered.contains("/js/pms-popup.js"));
	}

	@Test
	void rendersGoalListWithPopupAndProcessingFeedback() {
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		GoalDTO goal = new GoalDTO();
		goal.setId(1L);
		goal.setGoalTitle("Improve service quality");
		context.setVariable("goals", List.of(goal));
		context.setVariable("assignedAppraiserGoalIds", Set.of());

		String rendered = templateEngine.process("goal/goal-list", context);

		assertTrue(rendered.contains("data-processing-link"));
		assertTrue(rendered.contains("/js/NavigationLinkProcessing.js"));
		assertTrue(rendered.contains("/js/pms-popup.js"));
	}

	@Test
	void rendersExecutiveGoalSheetSetterWithPopupAndFormProcessingFeedback() {
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("canCreateConfiguration", true);
		context.setVariable("canEditConfiguration", true);
		context.setVariable("canDeleteConfiguration", true);
		context.setVariable("roles", List.of());
		context.setVariable("executiveRoles", List.of());
		context.setVariable("configurations", List.of());
		context.setVariable("_csrf",
				new org.springframework.security.web.csrf.DefaultCsrfToken("X-CSRF-TOKEN", "_csrf", "test-token"));

		String rendered = templateEngine.process("master/executive-goal-sheet-setter-list", context);

		assertTrue(rendered.contains("/js/ButtonSpinnerForAllForm.js"));
		assertTrue(rendered.contains("/js/pms-popup.js"));
	}

	@Test
	void rendersStrategicObjectiveListWithPopupAndProcessingFeedback() {
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("objectives", List.of());

		String list = templateEngine.process("strategicobjective/strategic-objective-list", context);

		assertTrue(list.contains("data-processing-link"));
		assertTrue(list.contains("/js/NavigationLinkProcessing.js"));
		assertTrue(list.contains("/js/pms-popup.js"));
	}

	@Test
	void rendersBscPerspectiveListWithPopupAndProcessingFeedback() {
		MockServletContext servletContext = new MockServletContext();
		MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
		MockHttpServletResponse response = new MockHttpServletResponse();
		WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servletContext)
				.buildExchange(request, response), Locale.getDefault());
		context.setVariable("perspectives", List.of());

		String rendered = templateEngine.process("bsc/bsc-perspective-list", context);

		assertTrue(rendered.contains("data-processing-link"));
		assertTrue(rendered.contains("/js/NavigationLinkProcessing.js"));
		assertTrue(rendered.contains("/js/pms-popup.js"));
	}

}
