package com.pms.system.reports.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.dashboard.service.DashboardService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.KpiStatus;
import com.pms.system.enums.ReviewStatus;
import com.pms.system.feedback.service.Feedback360ReportService;
import com.pms.system.goal.service.GoalAchievementCalculator;
import com.pms.system.pms.dto.Feedback360FinalReportDTO;
import com.pms.system.pms.entity.BscPerspective;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.PerformancePlan;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.repository.BscPerspectiveRepository;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PmsReportService {

	private static final String CORPORATE_TEMPLATE = "CorporateScorecard_Assessment";
	private static final Set<String> REPORT_CODES = Set.of(
			"employee-performance", "goal-achievement", "goal-status", "department-performance",
			"department-comparison", "corporate-performance", "kpi-achievement", "appraisal-summary",
			"appraisal-status", "feedback-360", "top-performers", "low-performers", "consolidated-pms");

	private final DashboardService dashboardService;
	private final EmployeeRepository employeeRepository;
	private final GoalSheetRepository goalSheetRepository;
	private final GoalRepository goalRepository;
	private final PerformanceCycleRepository performanceCycleRepository;
	private final PerformancePlanRepository performancePlanRepository;
	private final PerformanceReviewRepository performanceReviewRepository;
	private final BscPerspectiveRepository bscPerspectiveRepository;
	private final Feedback360ReportService feedback360ReportService;

	public ReportOptions getOptions(String username) {
		Set<Long> visibleEmployeeIds = dashboardService.getVisibleEmployeeIds(username);
		List<Employee> employees = employeeRepository.findAllById(visibleEmployeeIds).stream()
				.sorted(Comparator.comparing(Employee::getEmployeeName,
						Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
				.toList();
		Map<String, String> departments = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
		for (Employee employee : employees) {
			String code = departmentCode(employee);
			if (code != null) {
				departments.putIfAbsent(code, departmentName(employee));
			}
		}
		Map<String, String> designations = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
		for (Employee employee : employees) {
			if (hasText(employee.getDesignationCode())) {
				designations.putIfAbsent(employee.getDesignationCode(),
						hasText(employee.getPositionJobTitle()) ? employee.getPositionJobTitle()
								: employee.getDesignationCode());
			}
		}
		List<String> scorecards = goalSheetRepository.findAll().stream()
				.filter(PmsReportService::isCorporate)
				.map(GoalSheet::getSheetTitle)
				.filter(PmsReportService::hasText).distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
		List<String> categories = bscPerspectiveRepository.findAll().stream()
				.map(BscPerspective::getPerspectiveName).filter(PmsReportService::hasText)
				.distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
		List<PerformanceCycle> cycles = performanceCycleRepository.findAllByOrderByPerformanceYearDescStartDateDesc();
		return new ReportOptions(
				cycles,
				cycles.stream().map(PerformanceCycle::getPerformanceYear).filter(Objects::nonNull)
						.distinct().sorted(Comparator.reverseOrder()).toList(),
				employees,
				departments.entrySet().stream().map(entry -> new FilterOption(entry.getKey(), entry.getValue())).toList(),
				designations.entrySet().stream()
						.map(entry -> new FilterOption(entry.getKey(), entry.getValue())).toList(),
				scorecards,
				categories);
	}

	public List<ReportLink> getReportLinks() {
		return List.of("employee-performance", "top-performers", "low-performers", "feedback-360",
				"goal-achievement", "goal-status", "department-performance", "department-comparison",
				"appraisal-summary", "appraisal-status", "corporate-performance", "kpi-achievement",
				"consolidated-pms").stream().map(code -> new ReportLink(code, title(code))).toList();
	}

	public ReportData generate(String reportCode, ReportFilters requestedFilters, String username) {
		String code = normalizeCode(reportCode);
		ReportFilters filters = requestedFilters == null ? ReportFilters.empty() : requestedFilters;
		validateFilters(code, filters);

		Set<Long> visibleEmployeeIds = dashboardService.getVisibleEmployeeIds(username);
		if (filters.employeeId() != null && !visibleEmployeeIds.contains(filters.employeeId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"The selected employee is outside your reporting access scope.");
		}
		List<Employee> employees = employeeRepository.findAllById(visibleEmployeeIds).stream()
				.filter(employee -> matchesEmployee(employee, filters))
				.toList();
		Map<Long, Employee> employeesById = employees.stream()
				.collect(Collectors.toMap(Employee::getId, Function.identity()));
		List<PerformanceCycle> cycles = performanceCycleRepository.findAllByOrderByPerformanceYearDescStartDateDesc()
				.stream().filter(cycle -> matchesCycle(cycle, filters)).toList();
		Set<Long> cycleIds = cycles.stream().map(PerformanceCycle::getId).collect(Collectors.toSet());
		Map<Long, PerformanceCycle> cyclesById = cycles.stream()
				.collect(Collectors.toMap(PerformanceCycle::getId, Function.identity()));

		List<GoalSheet> sheets = goalSheetRepository.findAll().stream()
				.filter(sheet -> !Boolean.FALSE.equals(sheet.getActive()))
				.filter(sheet -> sheet.getPerformanceCycleId() != null
						&& (filters.performanceCycleId() == null && filters.financialYear() == null
								|| cycleIds.contains(sheet.getPerformanceCycleId())))
				.filter(sheet -> isCorporateReport(code) ? isCorporate(sheet)
						: !isCorporate(sheet) && sheet.getEmployeeId() != null
								&& employeesById.containsKey(sheet.getEmployeeId()))
				.filter(sheet -> matchesSheet(sheet, filters, employeesById))
				.toList();
		Set<Long> sheetIds = sheets.stream().map(GoalSheet::getId).collect(Collectors.toSet());
		List<Goal> goals = sheetIds.isEmpty() ? List.of() : goalRepository.findByGoalSheetIdIn(sheetIds).stream()
				.filter(goal -> !Boolean.FALSE.equals(goal.getActive()))
				.filter(goal -> matchesGoalStatus(goal, filters))
				.toList();
		Map<Long, GoalSheet> sheetsById = sheets.stream()
				.collect(Collectors.toMap(GoalSheet::getId, Function.identity()));
		Map<Long, List<Goal>> goalsBySheetId = goals.stream()
				.collect(Collectors.groupingBy(Goal::getGoalSheetId));
		Map<Long, List<Goal>> allSelectedGoalsBySheet = !isCorporateReport(code) || sheetIds.isEmpty() ? Map.of()
				: goalRepository.findByGoalSheetIdIn(sheetIds).stream()
						.filter(goal -> !Boolean.FALSE.equals(goal.getActive()))
						.collect(Collectors.groupingBy(Goal::getGoalSheetId));
		List<GoalSheet> corporateSheets = "consolidated-pms".equals(code)
				? goalSheetRepository.findAll().stream()
						.filter(sheet -> !Boolean.FALSE.equals(sheet.getActive()) && isCorporate(sheet)
								&& cycleIds.contains(sheet.getPerformanceCycleId()))
						.toList()
				: List.of();
		Set<Long> corporateSheetIds = corporateSheets.stream().map(GoalSheet::getId).collect(Collectors.toSet());
		Map<Long, List<Goal>> corporateGoalsBySheet = corporateSheetIds.isEmpty() ? Map.of()
				: goalRepository.findByGoalSheetIdIn(corporateSheetIds).stream()
						.filter(goal -> !Boolean.FALSE.equals(goal.getActive()))
						.collect(Collectors.groupingBy(Goal::getGoalSheetId));

		Map<Long, PerformancePlan> plansById = loadPlans(employeesById.keySet(), cycleIds).stream()
				.collect(Collectors.toMap(PerformancePlan::getId, Function.identity()));
		List<PerformanceReview> reviews = plansById.isEmpty() ? List.of()
				: performanceReviewRepository.findByPerformancePlanIdIn(plansById.keySet());
		List<PerformanceReview> filteredReviews = reviews.stream()
				.filter(review -> !hasText(filters.appraisalStatus())
						|| review.getStatus() != null
								&& review.getStatus().name().equalsIgnoreCase(filters.appraisalStatus()))
				.toList();
		Map<Long, PerformanceReview> reviewsByPlan = selectedReviews(filteredReviews);

		List<String> columns = columns(code);
		List<List<String>> rows = switch (code) {
			case "employee-performance" -> employeePerformanceRows(employees, cycles, sheets, goalsBySheetId,
					reviewsByPlan, plansById, cyclesById);
			case "goal-achievement", "goal-status" -> goalRows(code, goals, sheetsById, employeesById, cyclesById);
			case "department-performance", "department-comparison" -> departmentRows(employees, goals, sheetsById,
					employeesById, plansById, reviewsByPlan, cyclesById);
			case "corporate-performance", "kpi-achievement" -> corporateRows(goals, sheetsById,
					allSelectedGoalsBySheet, cyclesById, filters);
			case "appraisal-summary", "appraisal-status" -> appraisalRows(filteredReviews, plansById, employeesById,
					cyclesById, filters);
			case "feedback-360" -> feedbackRows(employees, cycles, filters);
			case "top-performers", "low-performers" -> performerRows(code, employees, goals, sheetsById,
					reviewsByPlan, plansById, cyclesById, filters);
			case "consolidated-pms" -> consolidatedRows(employees, cycles, goalsBySheetId, sheets, reviewsByPlan,
					plansById, cyclesById, corporateSheets, corporateGoalsBySheet);
			default -> List.of();
		};
		String organizationName = employees.stream().map(Employee::getCompanyName).filter(PmsReportService::hasText)
				.findFirst().orElse("Performance Management System");
		return new ReportData(code, title(code), columns, rows, filters, organizationName);
	}

	private List<PerformancePlan> loadPlans(Set<Long> employeeIds, Set<Long> cycleIds) {
		return employeeIds.isEmpty() || cycleIds.isEmpty() ? List.of()
				: performancePlanRepository.findByEmployeeIdInAndPerformanceCycleIdIn(employeeIds, cycleIds);
	}

	private Map<Long, PerformanceReview> selectedReviews(List<PerformanceReview> reviews) {
		Map<Long, PerformanceReview> selected = new LinkedHashMap<>();
		reviews.stream().sorted(Comparator.comparing(PerformanceReview::getReviewDate,
						Comparator.nullsLast(Comparator.naturalOrder()))
				.thenComparing(PerformanceReview::getId, Comparator.nullsLast(Comparator.naturalOrder())))
				.forEach(review -> selected.merge(review.getPerformancePlanId(), review,
						(first, next) -> preferReleased(next, first) ? next : first));
		return selected;
	}

	private boolean preferReleased(PerformanceReview candidate, PerformanceReview current) {
		if ((candidate.getFinalRatingReleasedAt() != null) != (current.getFinalRatingReleasedAt() != null)) {
			return candidate.getFinalRatingReleasedAt() != null;
		}
		if ("YEAR_END".equals(String.valueOf(candidate.getReviewType()))
				!= "YEAR_END".equals(String.valueOf(current.getReviewType()))) {
			return "YEAR_END".equals(String.valueOf(candidate.getReviewType()));
		}
		return candidate.getId() != null && current.getId() != null
				&& candidate.getId() > current.getId();
	}

	private List<List<String>> employeePerformanceRows(List<Employee> employees, List<PerformanceCycle> cycles,
			List<GoalSheet> sheets, Map<Long, List<Goal>> goalsBySheetId, Map<Long, PerformanceReview> reviewsByPlan,
			Map<Long, PerformancePlan> plansById, Map<Long, PerformanceCycle> cyclesById) {
		List<List<String>> rows = new ArrayList<>();
		Map<SheetKey, GoalSheet> sheetByEmployeeAndCycle = new LinkedHashMap<>();
		sheets.forEach(sheet -> sheetByEmployeeAndCycle.put(new SheetKey(sheet.getEmployeeId(),
				sheet.getPerformanceCycleId()), sheet));
		for (Employee employee : employees) {
			for (PerformanceCycle cycle : cycles) {
				GoalSheet sheet = sheetByEmployeeAndCycle.get(new SheetKey(employee.getId(), cycle.getId()));
				List<Goal> goals = sheet == null ? List.of() : goalsBySheetId.getOrDefault(sheet.getId(), List.of());
				PerformancePlan plan = plansById.values().stream()
						.filter(value -> Objects.equals(value.getEmployeeId(), employee.getId())
								&& Objects.equals(value.getPerformanceCycleId(), cycle.getId()))
						.findFirst().orElse(null);
				PerformanceReview review = plan == null ? null : reviewsByPlan.get(plan.getId());
				if (sheet == null && plan == null) {
					continue;
				}
				String feedbackScore = feedbackScore(employee.getId(), cycle);
				String competencies = competencySummary(employee.getId(), cycle.getPerformanceYear());
				if (goals.isEmpty()) {
					rows.add(List.of(text(employee.getEmployeeCode()), text(employee.getEmployeeName()),
							text(employee.getPositionJobTitle()), departmentName(employee), cycleLabel(cycle),
							"", "", "", "", "", releasedScore(review), competencies,
							text(review == null ? null : review.getManagerComments()), feedbackScore,
							improvementAreas(employee.getId(), cycle.getPerformanceYear())));
					continue;
				}
				for (Goal goal : goals) {
					rows.add(List.of(text(employee.getEmployeeCode()), text(employee.getEmployeeName()),
							text(employee.getPositionJobTitle()), departmentName(employee), cycleLabel(cycle),
							text(goal.getGoalTitle()), text(goal.getDescription()), text(goal.getTarget()),
							text(goal.getActualValue()), percentage(goalAchievement(goal, sheet)),
							text(goal.getStatus()), releasedScore(review), competencies,
							text(review == null ? null : review.getManagerComments()),
							feedbackScore, improvementAreas(employee.getId(), cycle.getPerformanceYear())));
				}
			}
		}
		return rows;
	}

	private List<List<String>> goalRows(String code, List<Goal> goals, Map<Long, GoalSheet> sheetsById,
			Map<Long, Employee> employeesById, Map<Long, PerformanceCycle> cyclesById) {
		return goals.stream().filter(goal -> {
			GoalSheet sheet = sheetsById.get(goal.getGoalSheetId());
			return sheet != null && !isCorporate(sheet);
		}).map(goal -> {
			GoalSheet sheet = sheetsById.get(goal.getGoalSheetId());
			Employee employee = employeesById.get(sheet.getEmployeeId());
			PerformanceCycle cycle = cyclesById.get(sheet.getPerformanceCycleId());
			return List.of(text(goal.getGoalCode()), text(goal.getGoalTitle()),
					text(employee == null ? null : employee.getEmployeeCode()),
					text(employee == null ? null : employee.getEmployeeName()),
					departmentName(employee), cycleLabel(cycle), text(goal.getTarget()), text(goal.getActualValue()),
					percentage(goalAchievement(goal, sheet)), text(goal.getWeightage()),
					text(goal.getStatus()), text(goal.getStartDate()), text(goal.getDeadline()));
		}).toList();
	}

	private List<List<String>> departmentRows(List<Employee> employees, List<Goal> goals,
			Map<Long, GoalSheet> sheetsById, Map<Long, Employee> employeesById,
			Map<Long, PerformancePlan> plansById, Map<Long, PerformanceReview> reviewsByPlan,
			Map<Long, PerformanceCycle> cyclesById) {
		Map<String, List<Employee>> byDepartment = employees.stream()
				.collect(Collectors.groupingBy(employee -> departmentCode(employee) == null
						? "Unassigned" : departmentCode(employee), LinkedHashMap::new, Collectors.toList()));
		List<List<String>> rows = new ArrayList<>();
		for (Map.Entry<String, List<Employee>> entry : byDepartment.entrySet()) {
			Set<Long> employeeIds = entry.getValue().stream().map(Employee::getId).collect(Collectors.toSet());
			List<Goal> departmentGoals = goals.stream().filter(goal -> {
				GoalSheet sheet = sheetsById.get(goal.getGoalSheetId());
				return sheet != null && employeeIds.contains(sheet.getEmployeeId());
			}).toList();
			long completed = departmentGoals.stream().filter(goal -> goal.getStatus() == KpiStatus.COMPLETED).count();
			long overdue = departmentGoals.stream().filter(PmsReportService::isOverdue).count();
			long inProgress = departmentGoals.stream().filter(goal -> goal.getStatus() == KpiStatus.IN_PROGRESS).count();
			BigDecimal achievement = average(departmentGoals.stream().map(goal -> {
				GoalSheet sheet = sheetsById.get(goal.getGoalSheetId());
				return goalAchievement(goal, sheet);
			}).toList());
			List<BigDecimal> ratings = plansById.values().stream()
					.filter(plan -> employeeIds.contains(plan.getEmployeeId()))
					.map(plan -> reviewsByPlan.get(plan.getId()))
					.filter(Objects::nonNull).filter(review -> review.getFinalRatingReleasedAt() != null)
					.map(PmsReportService::rating).filter(Objects::nonNull).toList();
			rows.add(List.of(entry.getValue().stream().map(PmsReportService::departmentName).findFirst().orElse(entry.getKey()),
					entry.getKey(), text(employeeIds.size()), text(departmentGoals.size()), text(completed),
					text(inProgress), text(overdue), percentage(achievement), decimal(average(ratings)),
					achievement == null ? "No goal results available" : "Based on selected cycle and goals"));
		}
		return rows;
	}

	private List<List<String>> corporateRows(List<Goal> goals, Map<Long, GoalSheet> sheetsById,
			Map<Long, List<Goal>> allGoalsBySheet, Map<Long, PerformanceCycle> cyclesById,
			ReportFilters filters) {
		List<List<String>> rows = new ArrayList<>();
		Map<Long, String> categories = bscPerspectiveRepository.findAll().stream()
				.collect(Collectors.toMap(BscPerspective::getId, BscPerspective::getPerspectiveName));
		for (Goal goal : goals) {
			GoalSheet sheet = sheetsById.get(goal.getGoalSheetId());
			if (sheet == null || !isCorporate(sheet)
					|| filters.corporateScorecard() != null
							&& !filters.corporateScorecard().equals(sheet.getSheetTitle())) {
				continue;
			}
			String category = categories.getOrDefault(goal.getBscPerspectiveId(), "");
			if (hasText(filters.kpiCategory()) && !filters.kpiCategory().equalsIgnoreCase(category)) {
				continue;
			}
			BigDecimal weightedScore = corporateWeightedScore(sheet,
					allGoalsBySheet.getOrDefault(sheet.getId(), List.of()));
			rows.add(List.of(text(goal.getGoalCode()), text(goal.getGoalTitle()), text(goal.getDescription()),
					text(goal.getTarget()), text(goal.getActualValue()),
					percentage(GoalAchievementCalculator.calculatePercentage(goal.getTarget(), goal.getActualValue())),
					text(goal.getWeightage()), text(goal.getManualScore()), decimal(weightedScore),
					text(goal.getStatus()), category,
					cycleLabel(cyclesById.get(sheet.getPerformanceCycleId()))));
		}
		return rows;
	}

	private List<List<String>> appraisalRows(List<PerformanceReview> reviews,
			Map<Long, PerformancePlan> plansById, Map<Long, Employee> employeesById,
			Map<Long, PerformanceCycle> cyclesById, ReportFilters filters) {
		return reviews.stream()
				.filter(review -> filters.minimumRating() == null || rating(review) != null
						&& rating(review).compareTo(BigDecimal.valueOf(filters.minimumRating())) >= 0)
				.filter(review -> filters.maximumRating() == null || rating(review) != null
						&& rating(review).compareTo(BigDecimal.valueOf(filters.maximumRating())) <= 0)
				.map(review -> {
					PerformancePlan plan = plansById.get(review.getPerformancePlanId());
					Employee employee = plan == null ? null : employeesById.get(plan.getEmployeeId());
					PerformanceCycle cycle = plan == null ? null : cyclesById.get(plan.getPerformanceCycleId());
					return List.of(text(employee == null ? null : employee.getEmployeeCode()),
							text(employee == null ? null : employee.getEmployeeName()),
							departmentName(employee), cycleLabel(cycle), text(review.getReviewType()),
							text(review.getStatus()), releasedScore(review),
							competencySummary(plan == null ? null : plan.getEmployeeId(),
									cycle == null ? null : cycle.getPerformanceYear()),
							releasedScore(review), reviewerName(review, employeesById),
							text(review.getReviewedAt() == null ? review.getReviewDate() : review.getReviewedAt()));
				}).toList();
	}

	private List<List<String>> feedbackRows(List<Employee> employees, List<PerformanceCycle> cycles,
			ReportFilters filters) {
		List<List<String>> rows = new ArrayList<>();
		for (Employee employee : employees) {
			List<Feedback360FinalReportDTO> approvedReports =
					feedback360ReportService.getApprovedFinalReportsForEmployee(employee.getId());
			for (Feedback360FinalReportDTO report : approvedReports) {
				PerformanceCycle cycle = cycles.stream()
						.filter(value -> Objects.equals(value.getPerformanceYear(), report.cycleYear()))
						.findFirst().orElse(null);
				if (cycle == null || filters.performanceCycleId() != null
						&& !Objects.equals(cycle.getId(), filters.performanceCycleId())) {
					continue;
				}
				String competencies = report.competencies().stream()
						.map(value -> value.category() + ": " + decimal(value.othersAverageScore()))
						.collect(Collectors.joining("; "));
				BigDecimal selfScore = average(report.questions().stream()
						.map(Feedback360FinalReportDTO.QuestionResult::selfAverageScore).toList());
				Map<String, BigDecimal> categoryScores =
						feedback360ReportService.getApprovedReviewerCategoryAverages(employee.getId(),
								report.cycleYear());
				String feedbackSummary = "Strengths: "
						+ report.strengths().stream().map(Feedback360FinalReportDTO.QuestionInsight::questionText)
								.collect(Collectors.joining(", "))
						+ "; Areas for improvement: "
						+ report.developmentNeeds().stream()
								.map(Feedback360FinalReportDTO.QuestionInsight::questionText)
								.collect(Collectors.joining(", "));
				rows.add(List.of(text(employee.getEmployeeCode()), text(employee.getEmployeeName()),
						departmentName(employee), report.cycleName(), decimal(selfScore),
						decimal(categoryScores.get("SUPERVISOR")), decimal(categoryScores.get("PEER")),
						decimal(categoryScores.get("SUBORDINATE")), competencies, decimal(report.finalScore()),
						feedbackSummary, "Approved category aggregates; reviewer identities withheld"));
			}
		}
		return rows;
	}

	private List<List<String>> performerRows(String code, List<Employee> employees, List<Goal> goals,
			Map<Long, GoalSheet> sheetsById, Map<Long, PerformanceReview> reviewsByPlan,
			Map<Long, PerformancePlan> plansById, Map<Long, PerformanceCycle> cyclesById, ReportFilters filters) {
		Map<Long, List<Goal>> goalsByEmployee = goals.stream().filter(goal -> {
			GoalSheet sheet = sheetsById.get(goal.getGoalSheetId());
			return sheet != null && sheet.getEmployeeId() != null;
		}).collect(Collectors.groupingBy(goal -> sheetsById.get(goal.getGoalSheetId()).getEmployeeId()));
		List<List<String>> rows = new ArrayList<>();
		for (Employee employee : employees) {
			List<PerformancePlan> employeePlans = plansById.values().stream()
					.filter(plan -> Objects.equals(plan.getEmployeeId(), employee.getId())).toList();
			PerformanceReview review = employeePlans.stream().map(plan -> reviewsByPlan.get(plan.getId()))
					.filter(Objects::nonNull).filter(value -> value.getFinalRatingReleasedAt() != null)
					.max(Comparator.comparing(PmsReportService::rating, Comparator.nullsFirst(Comparator.naturalOrder())))
					.orElse(null);
			BigDecimal score = rating(review);
			if (score == null || filters.minimumRating() != null
					&& score.compareTo(BigDecimal.valueOf(filters.minimumRating())) < 0
					|| filters.maximumRating() != null
							&& score.compareTo(BigDecimal.valueOf(filters.maximumRating())) > 0) {
				continue;
			}
			List<BigDecimal> achievements = goalsByEmployee.getOrDefault(employee.getId(), List.of()).stream()
					.map(goal -> goalAchievement(goal, sheetsById.get(goal.getGoalSheetId())))
					.filter(Objects::nonNull).toList();
			BigDecimal achievement = average(achievements);
			if ("low-performers".equals(code)) {
				PerformancePlan selectedPlan = review == null ? null : plansById.get(review.getPerformancePlanId());
				PerformanceCycle selectedCycle = selectedPlan == null ? null
						: cyclesById.get(selectedPlan.getPerformanceCycleId());
				rows.add(List.of(text(employee.getEmployeeCode()), text(employee.getEmployeeName()),
						departmentName(employee), decimal(score), percentage(achievement),
						improvementAreas(employee.getId(),
								selectedCycle == null ? null : selectedCycle.getPerformanceYear()),
						text(review == null ? null : review.getManagerComments()), ""));
			} else {
				rows.add(List.of(text(employee.getEmployeeCode()), text(employee.getEmployeeName()),
						departmentName(employee), decimal(score), percentage(achievement), ""));
			}
		}
		Comparator<List<String>> comparator = Comparator.comparing(row -> parseDecimal(row.get(3)),
				Comparator.nullsLast(Comparator.naturalOrder()));
		if ("top-performers".equals(code)) {
			comparator = comparator.reversed();
		}
		rows.sort(comparator);
		int limit = filters.employeeLimit() == null ? 10 : filters.employeeLimit();
		List<List<String>> limitedRows = rows.stream().limit(limit).toList();
		List<List<String>> rankedRows = new ArrayList<>();
		for (int index = 0; index < limitedRows.size(); index++) {
			List<String> row = limitedRows.get(index);
			List<String> ranked = new ArrayList<>(row);
			ranked.set(ranked.size() - 1, Integer.toString(index + 1));
			rankedRows.add(List.copyOf(ranked));
		}
		return List.copyOf(rankedRows);
	}

	private List<List<String>> consolidatedRows(List<Employee> employees, List<PerformanceCycle> cycles,
			Map<Long, List<Goal>> goalsBySheetId, List<GoalSheet> sheets,
			Map<Long, PerformanceReview> reviewsByPlan, Map<Long, PerformancePlan> plansById,
			Map<Long, PerformanceCycle> cyclesById, List<GoalSheet> corporateSheets,
			Map<Long, List<Goal>> corporateGoalsBySheet) {
		List<List<String>> rows = new ArrayList<>();
		for (Employee employee : employees) {
			for (PerformanceCycle cycle : cycles) {
				List<GoalSheet> employeeSheets = sheets.stream().filter(sheet ->
						Objects.equals(sheet.getEmployeeId(), employee.getId())
								&& Objects.equals(sheet.getPerformanceCycleId(), cycle.getId())).toList();
				List<Goal> employeeGoals = employeeSheets.stream()
						.flatMap(sheet -> goalsBySheetId.getOrDefault(sheet.getId(), List.of()).stream()).toList();
				PerformancePlan plan = plansById.values().stream().filter(value ->
						Objects.equals(value.getEmployeeId(), employee.getId())
								&& Objects.equals(value.getPerformanceCycleId(), cycle.getId()))
						.findFirst().orElse(null);
				PerformanceReview review = plan == null ? null : reviewsByPlan.get(plan.getId());
				GoalSheet corporateSheet = corporateSheets.stream().filter(value ->
						Objects.equals(value.getPerformanceCycleId(), cycle.getId())).findFirst().orElse(null);
				String corporateScore = corporateSheet == null ? ""
						: decimal(corporateWeightedScore(corporateSheet,
								corporateGoalsBySheet.getOrDefault(corporateSheet.getId(), List.of())));
				rows.add(List.of(text(employee.getEmployeeCode()), text(employee.getEmployeeName()),
						departmentName(employee), cycleLabel(cycle), text(employeeGoals.size()),
						percentage(average(employeeGoals.stream()
								.map(goal -> goalAchievement(goal, sheets.stream()
										.filter(sheet -> Objects.equals(sheet.getId(), goal.getGoalSheetId()))
										.findFirst().orElse(null)))
								.toList())),
						releasedScore(review), competencySummary(employee.getId(), cycle.getPerformanceYear()),
						feedbackScore(employee.getId(), cycle), corporateScore));
			}
		}
		return rows;
	}

	private List<String> columns(String code) {
		return switch (code) {
			case "employee-performance" -> List.of("Employee ID", "Employee name", "Designation", "Department",
					"Performance cycle", "Goal", "Goal description", "Target", "Actual", "Achievement %",
					"Goal status", "Appraisal rating", "360 competency ratings", "Supervisor comments",
					"360 feedback score", "Areas for improvement");
			case "goal-achievement", "goal-status" -> List.of("Goal ID", "Goal title", "Employee ID",
					"Employee", "Department", "Cycle", "Target", "Actual", "Achievement %", "Weightage %",
					"Status", "Start date", "End date");
			case "department-performance", "department-comparison" -> List.of("Department", "Department code",
					"Employees", "Assigned goals", "Completed goals", "Goals in progress", "Overdue goals",
					"Average achievement %", "Average appraisal rating", "Performance summary");
			case "corporate-performance", "kpi-achievement" -> List.of("KPI ID", "Corporate KPI", "Description",
					"Target", "Actual", "Achievement %", "Weightage %", "KPI rating", "Overall scorecard rating",
					"Status", "KPI category",
					"Financial year / cycle");
			case "appraisal-summary", "appraisal-status" -> List.of("Employee ID", "Employee", "Department",
					"Cycle", "Appraisal type", "Appraisal status", "Goal performance rating",
					"360 competency ratings", "Overall appraisal rating", "Reviewer", "Completion date");
			case "feedback-360" -> List.of("Employee ID", "Employee", "Department", "Feedback cycle",
					"Self-assessment average", "Supervisor feedback average", "Peer feedback average",
					"Subordinate feedback average", "Competency-wise ratings", "Average feedback score",
					"Feedback summary", "Confidentiality");
			case "top-performers" -> List.of("Employee ID", "Employee", "Department",
					"Overall appraisal rating", "Goal achievement %", "Performance ranking");
			case "low-performers" -> List.of("Employee ID", "Employee", "Department",
					"Overall appraisal rating", "Goal achievement %", "Areas requiring improvement",
					"Supervisor recommendations", "Performance ranking");
			default -> List.of("Employee ID", "Employee", "Department", "Cycle", "Assigned goals",
					"Goal achievement %", "Appraisal rating", "360 competency ratings",
					"Approved 360 score", "Corporate scorecard results");
		};
	}

	private String title(String code) {
		Map<String, String> titles = Map.ofEntries(
				Map.entry("employee-performance", "Employee Performance Report"),
				Map.entry("goal-achievement", "Goal Achievement Report"),
				Map.entry("goal-status", "Goal Status Report"),
				Map.entry("department-performance", "Department Performance Report"),
				Map.entry("department-comparison", "Department Comparison Report"),
				Map.entry("corporate-performance", "Corporate Performance Report"),
				Map.entry("kpi-achievement", "KPI Achievement Report"),
				Map.entry("appraisal-summary", "Appraisal Summary Report"),
				Map.entry("appraisal-status", "Appraisal Status Report"),
				Map.entry("feedback-360", "360-Degree Feedback Report"),
				Map.entry("top-performers", "Top Performers Report"),
				Map.entry("low-performers", "Low Performers Report"),
				Map.entry("consolidated-pms", "Consolidated PMS Report"));
		return titles.get(code);
	}

	private boolean matchesEmployee(Employee employee, ReportFilters filters) {
		return (filters.employeeId() == null || Objects.equals(filters.employeeId(), employee.getId()))
				&& (!hasText(filters.employeeName())
						|| employee.getEmployeeName() != null
								&& employee.getEmployeeName().toLowerCase(Locale.ROOT)
										.contains(filters.employeeName().trim().toLowerCase(Locale.ROOT)))
				&& (!hasText(filters.departmentCode())
						|| filters.departmentCode().equalsIgnoreCase(departmentCode(employee)))
				&& (!hasText(filters.designationCode())
						|| filters.designationCode().equalsIgnoreCase(employee.getDesignationCode()));
	}

	private boolean matchesCycle(PerformanceCycle cycle, ReportFilters filters) {
		return (filters.performanceCycleId() == null
						|| Objects.equals(filters.performanceCycleId(), cycle.getId()))
				&& (filters.financialYear() == null
						|| Objects.equals(filters.financialYear(), cycle.getPerformanceYear()));
	}

	private boolean matchesSheet(GoalSheet sheet, ReportFilters filters, Map<Long, Employee> employees) {
		Employee employee = employees.get(sheet.getEmployeeId());
		return employee == null || matchesEmployee(employee, filters);
	}

	private boolean matchesGoalStatus(Goal goal, ReportFilters filters) {
		if (!hasText(filters.goalStatus())) {
			return true;
		}
		if ("OVERDUE".equalsIgnoreCase(filters.goalStatus())) {
			return isOverdue(goal);
		}
		return goal.getStatus() != null && goal.getStatus().name().equalsIgnoreCase(filters.goalStatus());
	}

	private void validateFilters(String code, ReportFilters filters) {
		if (!REPORT_CODES.contains(code)) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found.");
		}
		if (filters.minimumRating() != null && (filters.minimumRating() < 0 || filters.minimumRating() > 5)
				|| filters.maximumRating() != null
						&& (filters.maximumRating() < 0 || filters.maximumRating() > 5)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ratings must be between 0 and 5.");
		}
		if (filters.minimumRating() != null && filters.maximumRating() != null
				&& filters.minimumRating() > filters.maximumRating()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Minimum performance rating cannot exceed the maximum rating.");
		}
		if (filters.employeeLimit() != null && (filters.employeeLimit() < 1 || filters.employeeLimit() > 500)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Employee count must be between 1 and 500.");
		}
		if (filters.financialYear() != null
				&& (filters.financialYear() < 1900 || filters.financialYear() > 9999)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid financial year.");
		}
		if (filters.employeeName() != null && filters.employeeName().length() > 100) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Employee name filter is too long.");
		}
		if (filters.performanceCycleId() != null
				&& performanceCycleRepository.findById(filters.performanceCycleId()).isEmpty()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Performance cycle not found.");
		}
		if (hasText(filters.goalStatus())) {
			try {
				if (!"OVERDUE".equalsIgnoreCase(filters.goalStatus())) {
					KpiStatus.valueOf(filters.goalStatus().trim().toUpperCase(Locale.ROOT));
				}
			} catch (IllegalArgumentException exception) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown goal status.");
			}
		}
		if (hasText(filters.appraisalStatus())) {
			try {
				ReviewStatus.valueOf(filters.appraisalStatus().trim().toUpperCase(Locale.ROOT));
			} catch (IllegalArgumentException exception) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown appraisal status.");
			}
		}
	}

	private String feedbackScore(Long employeeId, PerformanceCycle cycle) {
		if (employeeId == null || cycle == null || cycle.getPerformanceYear() == null) {
			return "";
		}
		return feedback360ReportService.getApprovedFinalReportsForEmployee(employeeId).stream()
				.filter(report -> Objects.equals(report.cycleYear(), cycle.getPerformanceYear()))
				.map(Feedback360FinalReportDTO::finalScore).filter(Objects::nonNull)
				.findFirst().map(PmsReportService::decimal).orElse("");
	}

	private String competencySummary(Long employeeId, Integer year) {
		if (employeeId == null || year == null) {
			return "";
		}
		return feedback360ReportService.getApprovedFinalReportsForEmployee(employeeId).stream()
				.filter(report -> Objects.equals(report.cycleYear(), year))
				.flatMap(report -> report.competencies().stream())
				.map(competency -> competency.category() + ": " + decimal(competency.othersAverageScore()))
				.collect(Collectors.joining("; "));
	}

	private String improvementAreas(Long employeeId, Integer year) {
		if (employeeId == null || year == null) {
			return "";
		}
		return feedback360ReportService.getApprovedFinalReportsForEmployee(employeeId).stream()
				.filter(report -> Objects.equals(report.cycleYear(), year))
				.flatMap(report -> report.developmentNeeds().stream())
				.map(Feedback360FinalReportDTO.QuestionInsight::questionText)
				.collect(Collectors.joining("; "));
	}

	private BigDecimal corporateWeightedScore(GoalSheet sheet, List<Goal> goals) {
		boolean scorableStatus = sheet.getStatus() == ApplicationStatus.ACCEPTED
				|| sheet.getStatus() == ApplicationStatus.IN_PROGRESS
				|| sheet.getStatus() == ApplicationStatus.COMPLETION_SUBMITTED
				|| sheet.getStatus() == ApplicationStatus.COMPLETED
				|| sheet.getStatus() == ApplicationStatus.APPROVED;
		if (!scorableStatus || sheet.getCorporateResultsApprovedAt() == null) {
			return null;
		}
		if (sheet.getCorporateResultsApprovedAt() != null && sheet.getCorporateResultsScore() != null) {
			BigDecimal approvedScore = sheet.getCorporateResultsScore();
			return approvedScore.compareTo(BigDecimal.ONE) < 0
					|| approvedScore.compareTo(BigDecimal.valueOf(5)) > 0
					|| approvedScore.scale() > 2 ? null : approvedScore;
		}
		if (goals.isEmpty() || goals.stream().anyMatch(goal -> goal.getManualScore() == null
				|| goal.getWeightage() == null || !Double.isFinite(goal.getWeightage())
				|| goal.getManualScore().scale() > 2 || goal.getManualScore().compareTo(BigDecimal.ONE) < 0
				|| goal.getManualScore().compareTo(BigDecimal.valueOf(5)) > 0
				|| goal.getWeightage() < 0 || goal.getWeightage() > 100)) {
			return null;
		}
		BigDecimal totalWeight = goals.stream().map(goal -> BigDecimal.valueOf(goal.getWeightage()))
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		if (totalWeight.subtract(BigDecimal.valueOf(100)).abs().compareTo(BigDecimal.valueOf(0.01)) > 0) {
			return null;
		}
		return goals.stream().map(goal -> goal.getManualScore()
						.multiply(BigDecimal.valueOf(goal.getWeightage()))
						.divide(BigDecimal.valueOf(100), 8, RoundingMode.HALF_UP))
				.reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
	}

	private BigDecimal goalAchievement(Goal goal, GoalSheet sheet) {
		if (goal == null) {
			return null;
		}
		if (isCorporate(sheet)) {
			return GoalAchievementCalculator.calculatePercentage(goal.getTarget(), goal.getActualValue());
		}
		return goal.getProgressPercentage() == null ? null
				: BigDecimal.valueOf(goal.getProgressPercentage()).setScale(2, RoundingMode.HALF_UP);
	}

	private static boolean isOverdue(Goal goal) {
		return goal.getStatus() != null && goal.getStatus() != KpiStatus.COMPLETED
				&& goal.getStatus() != KpiStatus.CANCELLED && goal.getDeadline() != null
				&& goal.getDeadline().toLocalDate().isBefore(LocalDate.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
	}

	private static boolean isCorporate(GoalSheet sheet) {
		return sheet != null && CORPORATE_TEMPLATE.equals(sheet.getTemplateCode());
	}

	private static boolean isCorporateReport(String code) {
		return "corporate-performance".equals(code) || "kpi-achievement".equals(code);
	}

	private static BigDecimal rating(PerformanceReview review) {
		if (review == null || review.getFinalRatingReleasedAt() == null) {
			return null;
		}
		return review.getConvergedRating() == null ? review.getFinalScore() : review.getConvergedRating();
	}

	private static String releasedScore(PerformanceReview review) {
		return decimal(rating(review));
	}

	private static String reviewerName(PerformanceReview review, Map<Long, Employee> employees) {
		if (review.getFinalSupervisorId() != null && employees.containsKey(review.getFinalSupervisorId())) {
			return text(employees.get(review.getFinalSupervisorId()).getEmployeeName());
		}
		return text(review.getReviewedBy());
	}

	private static BigDecimal average(List<BigDecimal> values) {
		List<BigDecimal> present = values.stream().filter(Objects::nonNull).toList();
		return present.isEmpty() ? null : present.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
				.divide(BigDecimal.valueOf(present.size()), 2, RoundingMode.HALF_UP);
	}

	private static BigDecimal parseDecimal(String value) {
		try {
			return value == null || value.isBlank() ? null : new BigDecimal(value);
		} catch (NumberFormatException exception) {
			return null;
		}
	}

	private static String percentage(BigDecimal value) {
		return value == null ? "" : value.stripTrailingZeros().toPlainString() + "%";
	}

	private static String decimal(BigDecimal value) {
		return value == null ? "" : value.stripTrailingZeros().toPlainString();
	}

	private static String departmentCode(Employee employee) {
		if (employee == null) {
			return null;
		}
		return hasText(employee.getDepartmentCode()) ? employee.getDepartmentCode().trim()
				: hasText(employee.getDepartment()) ? employee.getDepartment().trim() : null;
	}

	private static String departmentName(Employee employee) {
		if (employee == null) {
			return "";
		}
		return hasText(employee.getDepartment()) ? employee.getDepartment()
				: text(employee.getDepartmentCode());
	}

	private static String cycleLabel(PerformanceCycle cycle) {
		return cycle == null ? "" : text(cycle.getCycleName()) + " (" + text(cycle.getPerformanceYear()) + ")";
	}

	private static String normalizeCode(String code) {
		return code == null ? "" : code.trim().toLowerCase(Locale.ROOT);
	}

	private static boolean hasText(String value) {
		return value != null && !value.isBlank();
	}

	private static String text(Object value) {
		return value == null ? "" : value.toString();
	}

	public record ReportFilters(Long performanceCycleId, Integer financialYear, String departmentCode,
			Long employeeId, String employeeName, String designationCode, String goalStatus, String appraisalStatus,
			Double minimumRating, Double maximumRating, Integer employeeLimit,
			String corporateScorecard, String kpiCategory) {
		public static ReportFilters empty() {
			return new ReportFilters(null, null, null, null, null, null, null, null, null, null, null, null, null);
		}
	}

	public record ReportLink(String code, String title) {
	}

	private record SheetKey(Long employeeId, Long cycleId) {
	}

	public record ReportOptions(List<PerformanceCycle> cycles, List<Integer> financialYears, List<Employee> employees,
			List<FilterOption> departments, List<FilterOption> designations,
			List<String> corporateScorecards, List<String> kpiCategories) {
	}

	public record FilterOption(String value, String label) {
	}

	public record ReportData(String code, String title, List<String> columns, List<List<String>> rows,
			ReportFilters filters, String organizationName) {
		public String noResultsMessage() {
			return rows.isEmpty() ? "No records found for the selected filters." : "";
		}
	}
}
