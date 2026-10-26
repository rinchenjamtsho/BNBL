package com.pms.system.dashboard.service;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.enums.ApplicationStatus;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.pms.entity.RatingScale;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DashboardService {

	private final EmployeeRepository employeeRepository;
	private final GoalSheetRepository goalSheetRepository;
	private final GoalRepository goalRepository;
	private final PerformanceCycleRepository performanceCycleRepository;
	private final RatingScaleRepository ratingScaleRepository;
	private final UserRepository userRepository;

	@Transactional(readOnly = true)
	public DashboardData getDashboard(String username, Long cycleId) {
		User user = userRepository.findByUsername(username)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
		Employee employee = employeeRepository.findByEmailIgnoreCase(user.getEmailAddress() == null
				? "" : user.getEmailAddress().trim()).orElse(null);
		boolean administrator = user.getUserRoles().stream()
				.map(userRole -> normalize(userRole.getRole().getRoleName()))
				.anyMatch(role -> role.equals("admin") || role.equals("hr admin")
						|| role.equals("hr administrator") || role.equals("approver"));

		Scope scope = resolveScope(administrator, employee);
		if (cycleId != null && performanceCycleRepository.findById(cycleId).isEmpty()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Performance cycle not found.");
		}

		List<Employee> visibleEmployees = scope.allEmployees
				? employeeRepository.findAll()
				: employeeRepository.findAllById(scope.employeeIds);
		Set<Long> visibleEmployeeIds = visibleEmployees.stream().map(Employee::getId).collect(Collectors.toSet());
		List<GoalSheet> scopedSheets = goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc().stream()
				.filter(sheet -> visibleEmployeeIds.contains(sheet.getEmployeeId()))
				.toList();
		List<GoalSheet> visibleSheets = scopedSheets.stream()
				.filter(sheet -> cycleId == null || cycleId.equals(sheet.getPerformanceCycleId()))
				.toList();
		Set<Long> scopedSheetIds = scopedSheets.stream().map(GoalSheet::getId).collect(Collectors.toSet());
		List<Goal> scopedGoals = scopedSheetIds.isEmpty() ? List.of()
				: goalRepository.findByGoalSheetIdIn(scopedSheetIds).stream()
						.filter(goal -> !Boolean.FALSE.equals(goal.getActive()))
						.toList();
		Set<Long> visibleSheetIds = visibleSheets.stream().map(GoalSheet::getId).collect(Collectors.toSet());
		List<Goal> goals = scopedGoals.stream()
				.filter(goal -> visibleSheetIds.contains(goal.getGoalSheetId()))
				.toList();
		Map<Long, List<Goal>> goalsBySheet = goals.stream()
				.collect(Collectors.groupingBy(Goal::getGoalSheetId));
		Map<Long, List<Goal>> scopedGoalsBySheet = scopedGoals.stream()
				.collect(Collectors.groupingBy(Goal::getGoalSheetId));
		Map<Long, Employee> employeesById = visibleEmployees.stream()
				.collect(Collectors.toMap(Employee::getId, Function.identity(), (first, second) -> first));
		Map<Long, String> cycleNames = performanceCycleRepository.findAll().stream()
				.collect(Collectors.toMap(PerformanceCycle::getId, PerformanceCycle::getCycleName, (first, second) -> first));

		long completedSheets = visibleSheets.stream()
				.filter(sheet -> sheet.getStatus() == ApplicationStatus.COMPLETED
						|| sheet.getStatus() == ApplicationStatus.FINALIZED)
				.count();
		long inProgressSheets = visibleSheets.stream()
				.filter(sheet -> sheet.getStatus() == ApplicationStatus.IN_PROGRESS
						|| sheet.getStatus() == ApplicationStatus.ACCEPTED
						|| sheet.getStatus() == ApplicationStatus.COMPLETION_SUBMITTED)
				.count();
		long awaitingActionSheets = visibleSheets.stream()
				.filter(sheet -> sheet.getStatus() == ApplicationStatus.DRAFT
						|| sheet.getStatus() == ApplicationStatus.SUBMITTED
						|| sheet.getStatus() == ApplicationStatus.PENDING
						|| sheet.getStatus() == ApplicationStatus.REVISION_REQUESTED
						|| sheet.getStatus() == ApplicationStatus.APPROVED
						|| sheet.getStatus() == ApplicationStatus.VERIFIED
						|| sheet.getStatus() == ApplicationStatus.REJECTED
						|| sheet.getStatus() == ApplicationStatus.SENT_BACK_TO_APPLICANT
						|| sheet.getStatus() == ApplicationStatus.SENT_BACK_TO_VERIFIER)
				.count();
		double completionRate = goals.isEmpty() ? 0.0 : goals.stream()
				.map(Goal::getProgressPercentage).filter(value -> value != null)
				.mapToDouble(Double::doubleValue).average().orElse(0.0);

		List<StatusCount> statuses = visibleSheets.stream()
				.collect(Collectors.groupingBy(sheet -> sheet.getStatus() == null ? "Unknown"
						: displayStatus(sheet.getStatus()), Collectors.counting()))
				.entrySet().stream()
				.map(entry -> new StatusCount(entry.getKey(), entry.getValue()))
				.sorted(Comparator.comparing(StatusCount::status))
				.toList();

		List<SheetSummary> sheetSummaries = visibleSheets.stream()
				.map(sheet -> toSummary(sheet, employeesById.get(sheet.getEmployeeId()),
						cycleNames.get(sheet.getPerformanceCycleId()), goalsBySheet.getOrDefault(sheet.getId(), List.of())))
				.toList();
		List<CycleOption> cycles = performanceCycleRepository.findByActiveTrueOrderByPerformanceYearDescStartDateDesc()
				.stream()
				.map(cycle -> new CycleOption(cycle.getId(), cycle.getCycleName(), cycle.getPerformanceYear()))
				.toList();
		List<RatingScale> ratingScales = ratingScaleRepository.findByActiveTrueOrderByDisplayOrderAsc();
		Map<Long, RatingScale> ratingScalesById = ratingScales.stream()
				.collect(Collectors.toMap(RatingScale::getId, Function.identity(), (first, second) -> first));
		List<RatingCount> ratingDistribution = ratingScales.stream()
				.map(scale -> new RatingCount(scale.getRatingValue(), scale.getRatingName(),
						goals.stream().filter(goal -> scale.getId().equals(goal.getRatingScaleId())).count()))
				.toList();
		Map<Long, String> allCycleNames = performanceCycleRepository.findAll().stream()
				.collect(Collectors.toMap(PerformanceCycle::getId, PerformanceCycle::getCycleName,
						(first, second) -> first));
		List<CycleTrend> trends = scopedSheets.stream()
				.collect(Collectors.groupingBy(GoalSheet::getPerformanceCycleId))
				.entrySet().stream()
				.map(entry -> {
					List<Goal> cycleGoals = entry.getValue().stream()
							.flatMap(sheet -> scopedGoalsBySheet.getOrDefault(sheet.getId(), List.of()).stream())
							.toList();
					double averageCompletion = cycleGoals.stream().map(Goal::getProgressPercentage)
							.filter(value -> value != null).mapToDouble(Double::doubleValue).average().orElse(0.0);
					double averageRating = cycleGoals.stream()
							.map(Goal::getRatingScaleId)
							.filter(java.util.Objects::nonNull)
							.map(ratingScalesById::get)
							.filter(java.util.Objects::nonNull)
							.map(RatingScale::getRatingValue)
							.filter(java.util.Objects::nonNull)
							.mapToDouble(Double::doubleValue).average().orElse(0.0);
					return new CycleTrend(entry.getKey(), allCycleNames.getOrDefault(entry.getKey(), "Cycle"),
							round(averageCompletion), round(averageRating), entry.getValue().size());
				})
				.sorted(Comparator.comparing(CycleTrend::cycleId))
				.toList();

		Summary summary = new Summary(visibleEmployees.size(), visibleSheets.size(), goals.size(),
				goals.stream().filter(goal -> goal.getRatingScaleId() != null
						&& ratingScalesById.containsKey(goal.getRatingScaleId())).count(),
				completedSheets, inProgressSheets, awaitingActionSheets, round(completionRate));
		String viewerName = employee == null ? user.getFirstname() : employee.getEmployeeName();
		String roleTitle = employee == null || employee.getDesignation() == null
				? "Administrator" : employee.getDesignation().getDesignationName();
		return new DashboardData(scope.type, scope.label, viewerName, roleTitle, LocalDate.now(),
				summary, statuses, cycles, sheetSummaries, ratingDistribution, trends, cycleId);
	}

	private Scope resolveScope(boolean administrator, Employee employee) {
		if (administrator) {
			return new Scope(true, Set.of(), "organization", "Organization");
		}
		if (employee == null) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Your account is not linked to an employee profile.");
		}
		String designation = employee.getDesignation() == null ? "" : normalize(employee.getDesignation().getDesignationName());
		if (designation.contains("ceo") || designation.contains("chief executive")) {
			return new Scope(true, Set.of(), "organization", "Organization");
		}
		if (designation.contains("department head") || designation.contains("head of department")
				|| designation.contains("head")) {
			Set<Long> departmentIds = employee.getDepartment() == null ? new HashSet<>()
					: employeeRepository.findByDepartmentId(employee.getDepartment().getId()).stream()
							.map(Employee::getId).collect(Collectors.toSet());
			departmentIds.add(employee.getId());
			return new Scope(false, departmentIds, "department", "Department");
		}
		if (designation.contains("director") || designation.contains("chief")) {
			Set<Long> reportIds = findAllReports(employee.getId());
			reportIds.add(employee.getId());
			return new Scope(false, reportIds, "team", "My organization");
		}
		return new Scope(false, Set.of(employee.getId()), "individual", "My performance");
	}

	private Set<Long> findAllReports(Long managerId) {
		Set<Long> reportIds = new HashSet<>();
		ArrayDeque<Long> pendingManagers = new ArrayDeque<>();
		pendingManagers.add(managerId);
		while (!pendingManagers.isEmpty()) {
			Long currentManagerId = pendingManagers.removeFirst();
			for (Employee report : employeeRepository.findByManagerId(currentManagerId)) {
				if (report.getId() != null && reportIds.add(report.getId())) {
					pendingManagers.addLast(report.getId());
				}
			}
		}
		reportIds.remove(managerId);
		return reportIds;
	}

	private SheetSummary toSummary(GoalSheet sheet, Employee employee, String cycleName, List<Goal> goals) {
		double completion = goals.stream().map(Goal::getProgressPercentage).filter(value -> value != null)
				.mapToDouble(Double::doubleValue).average().orElse(0.0);
		long completedGoals = goals.stream().filter(goal -> goal.getProgressPercentage() != null
				&& goal.getProgressPercentage() >= 100.0).count();
		return new SheetSummary(sheet.getId(), sheet.getSheetCode(), sheet.getSheetTitle(),
				employee == null ? "Employee" : employee.getEmployeeName(),
				employee == null || employee.getDesignation() == null ? "" : employee.getDesignation().getDesignationName(),
				employee == null || employee.getDepartment() == null ? "" : employee.getDepartment().getDepartmentName(),
				cycleName == null ? "—" : cycleName, sheet.getStatus() == null ? "Unknown" : displayStatus(sheet.getStatus()),
				goals.size(), completedGoals, round(completion),
				sheet.getUpdatedAt() == null ? "" : sheet.getUpdatedAt().toString());
	}

	private static String displayStatus(ApplicationStatus status) {
		String normalized = status.name().toLowerCase(Locale.ROOT).replace('_', ' ');
		return Character.toUpperCase(normalized.charAt(0)) + normalized.substring(1);
	}

	private static String normalize(String value) {
		if (value == null) {
			return "";
		}
		String normalized = value.toLowerCase(Locale.ROOT).trim();
		if (normalized.startsWith("role_")) {
			normalized = normalized.substring("role_".length());
		}
		return normalized.replace('_', ' ');
	}

	private static double round(double value) {
		return Math.round(value * 10.0) / 10.0;
	}

	private record Scope(boolean allEmployees, Set<Long> employeeIds, String type, String label) {
	}

	public record DashboardData(String scope, String scopeLabel, String viewerName, String roleTitle,
			LocalDate asOfDate, Summary summary, List<StatusCount> statuses, List<CycleOption> cycles,
			List<SheetSummary> goalSheets, List<RatingCount> ratingDistribution, List<CycleTrend> trends,
			Long selectedCycleId) {
	}

	public record Summary(long employeeCount, long goalSheetCount, long goalCount, long ratedGoalCount,
			long completedSheets, long inProgressSheets, long awaitingActionSheets, double completionRate) {
	}

	public record StatusCount(String status, long count) {
	}

	public record CycleOption(Long id, String name, Integer year) {
	}

	public record RatingCount(Double ratingValue, String ratingName, long count) {
	}

	public record CycleTrend(Long cycleId, String cycleName, double averageCompletion,
			double averageRating, long goalSheetCount) {
	}

	public record SheetSummary(Long id, String sheetCode, String title, String employeeName,
			String designation, String department, String cycleName, String status, int goalCount,
			long completedGoals, double completionRate, String updatedAt) {
	}
}
