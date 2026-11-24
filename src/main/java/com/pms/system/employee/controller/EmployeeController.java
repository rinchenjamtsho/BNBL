package com.pms.system.employee.controller;

import java.security.Principal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import com.pms.system.employee.dto.EmployeeDocumentDTO;
import com.pms.system.employee.dto.EmployeeDocumentDownload;
import com.pms.system.employee.enums.EmployeeDocumentType;
import com.pms.system.employee.repository.EmployeeLifecycleHistoryRepository;
import com.pms.system.employee.service.EmployeeDocumentService;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;
import com.pms.system.enums.EmploymentStatus;
import com.pms.system.organization.service.OrganizationHierarchyService;
import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.dto.EmployeeDTO;
import com.pms.system.pms.dto.OrgChartDTO;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequiredArgsConstructor
@Controller
@RequestMapping("/employees")
public class EmployeeController {

	private final EmployeeService employeeService;
	private final EmployeeDocumentService employeeDocumentService;
	private final EmployeeLifecycleHistoryRepository lifecycleHistoryRepository;
	private final UserRepository userRepository;
	private final AuditLogService auditLogService;
	private final OrganizationHierarchyService organizationHierarchyService;

	// set the form to variable
	private static String DISPLAY_EMPLOYEE_LIST_FROM = "employee/employee-lst-form";

	// =====================================================
	// GET ALL EMPLOYEES
	// =====================================================

	@GetMapping("/all")
	public String showAllEmployees(@RequestParam(required = false) String q,
			@RequestParam(required = false) String department,
			@RequestParam(required = false) String branch,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String status, Model model, Principal principal) {

		log.info("Show all the employee");

		User user = requireSignedInUser(principal);
		List<EmployeeDTO> employees = filterEmployees(applyEmployeeScope(user, employeeService.getAllEmployees()),
				new EmployeeFilters(q, department, branch, category, status));
		model.addAttribute("q", q);
		model.addAttribute("departmentFilter", department);
		model.addAttribute("branchFilter", branch);
		model.addAttribute("categoryFilter", category);
		model.addAttribute("statusFilter", status);
		Long ownEmployeeId = user == null || user.getEmailAddress() == null ? null
				: employees.stream()
						.filter(employee -> employee.getEmail() != null
								&& user.getEmailAddress().trim().equalsIgnoreCase(employee.getEmail().trim()))
						.map(EmployeeDTO::getId)
						.findFirst()
						.orElse(null);
		model.addAttribute("canManageEmployeeDocuments", user != null && canManageEmployeeProfiles(user));
		model.addAttribute("ownEmployeeId", ownEmployeeId);
		model.addAttribute("employees", employees);
		model.addAttribute("totalEmployees", employees.size());
		model.addAttribute("activeEmployees",
				employees.stream().filter(employee -> EmploymentStatus.ACTIVE.equals(employee.getEmploymentStatus())).count());
		model.addAttribute("inactiveEmployees",
				employees.stream().filter(employee -> EmploymentStatus.INACTIVE.equals(employee.getEmploymentStatus())).count());

		return DISPLAY_EMPLOYEE_LIST_FROM;
	}

	@GetMapping("/export")
	public ResponseEntity<byte[]> exportEmployees(@RequestParam(required = false) String q,
			@RequestParam(required = false) String department,
			@RequestParam(required = false) String branch,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) String status, Principal principal, HttpServletRequest request) {
		User user = requireSignedInUser(principal);
		EmployeeFilters filters = new EmployeeFilters(q, department, branch, category, status);
		List<EmployeeDTO> employees = filterEmployees(applyEmployeeScope(user, employeeService.getAllEmployees()),
				filters);
		StringBuilder csv = new StringBuilder("Employee ID,Name,Department,Branch,Position,Category,Status\n");
		for (EmployeeDTO employee : employees) {
			csv.append(csvCell(employee.getEmployeeCode())).append(',')
					.append(csvCell(employee.getEmployeeName())).append(',')
					.append(csvCell(employee.getDepartment())).append(',')
					.append(csvCell(employee.getBranch())).append(',')
					.append(csvCell(employee.getPositionJobTitle())).append(',')
					.append(csvCell(employee.getEmployeeGroupName())).append(',')
					.append(csvCell(employee.getEmployeeStatus())).append("\r\n");
		}
		recordEmployeeExport(user, filters, employees.size(), request);
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.attachment().filename("employees.csv", StandardCharsets.UTF_8).build().toString())
				.body(csv.toString().getBytes(StandardCharsets.UTF_8));
	}

	private void recordEmployeeExport(User user, EmployeeFilters filters, int recordCount,
			HttpServletRequest request) {
		auditLogService.createAuditLog(AuditLogDTO.builder()
				.logCode("AUD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase())
				.userId(user.getId())
				.username(user.getUsername())
				.actionType(AuditActionType.EXPORTED)
				.entityType(AuditEntityType.EMPLOYEE)
				.newValue("CSV; recordCount=" + recordCount)
				.ipAddress(request.getRemoteAddr())
				.userAgent(request.getHeader("User-Agent"))
				.details("format=CSV; recordCount=" + recordCount
						+ "; filters=q=" + auditFilterValue(filters.query())
						+ ", department=" + auditFilterValue(filters.department())
						+ ", branch=" + auditFilterValue(filters.branch())
						+ ", category=" + auditFilterValue(filters.category())
						+ ", status=" + auditFilterValue(filters.status()))
				.build());
	}

	private static String auditFilterValue(String value) {
		if (!StringUtils.hasText(value)) {
			return "All";
		}
		String normalized = value.replace('\r', ' ').replace('\n', ' ').replace(';', ',').trim();
		return normalized.length() > 100 ? normalized.substring(0, 100) : normalized;
	}
	// =====================================================
	// GET EMPLOYEE BY ID
	// =====================================================

	@GetMapping("/{id}/profile")
	public String showEmployeeProfile(@PathVariable String id, @RequestParam(defaultValue = "work") String tab,
			Model model, Principal principal, HttpServletRequest request) {
		Long employeeId = resolveProfileEmployeeId(id, principal);
		User user = requireProfileAccess(employeeId, principal);
		recordEmployeeAccess(user, employeeId, AuditActionType.VIEWED, "Viewed employee profile.", request);
		EmployeeDTO employee = employeeService.getEmployeeById(employeeId);
		List<EmployeeDTO> employees = employeeService.getAllEmployees();
		List<EmployeeDTO> scopedEmployees = applyEmployeeScope(user, employees);
		EmployeeDTO manager = employee.getManagerId() == null ? null
				: employees.stream().filter(candidate -> employee.getManagerId().equals(candidate.getId()))
						.findFirst().orElse(null);
		List<EmployeeDTO> directReports = scopedEmployees.stream()
				.filter(candidate -> employeeId.equals(candidate.getManagerId()))
				.toList();
		List<EmployeeDTO> reportingChain = new ArrayList<>();
		Set<Long> reportingChainIds = new HashSet<>();
		EmployeeDTO reportingManager = manager;
		while (reportingManager != null && reportingChainIds.add(reportingManager.getId())) {
			reportingChain.add(0, reportingManager);
			if (reportingManager.getManagerId() == null) {
				break;
			}
			Long nextManagerId = reportingManager.getManagerId();
			reportingManager = employees.stream()
					.filter(candidate -> nextManagerId.equals(candidate.getId()))
					.findFirst()
					.orElse(null);
		}
		OrgChartDTO orgChart = organizationHierarchyService.getOrganizationTree(employeeId);

		model.addAttribute("employee", employee);
		model.addAttribute("manager", manager);
		model.addAttribute("directReports", directReports);
		model.addAttribute("reportingChain", reportingChain);
		model.addAttribute("orgChart", orgChart);
		model.addAttribute("lifecycleHistory",
				lifecycleHistoryRepository.findByEmployeeIdOrderBySourceChangedAtDescIdDesc(employeeId));
		model.addAttribute("resumes", employeeDocumentService.getDocuments(employeeId, EmployeeDocumentType.RESUME));
		model.addAttribute("certifications",
				employeeDocumentService.getDocuments(employeeId, EmployeeDocumentType.CERTIFICATION));
		model.addAttribute("activeTab", normalizeProfileTab(tab));
		model.addAttribute("canManageEmployeeDocuments", canManageEmployeeProfiles(user));
		return "employee/employee-profile";
	}

	@PostMapping("/{id}/profile/documents")
	public String uploadEmployeeDocument(@PathVariable Long id,
			@RequestParam EmployeeDocumentType documentType,
			@RequestParam("file") MultipartFile file, Principal principal, RedirectAttributes redirectAttributes) {
		User user = requireProfileAccess(id, principal);
		try {
			employeeDocumentService.upload(id, documentType, file, user.getUsername());
			redirectAttributes.addFlashAttribute("successMessage",
					documentType == EmployeeDocumentType.RESUME ? "Resume uploaded successfully."
							: "Certification uploaded successfully.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/employees/" + id + "/profile?tab="
				+ (documentType == EmployeeDocumentType.RESUME ? "resume" : "certifications");
	}

	@GetMapping("/profile/documents/{documentId}")
	public ResponseEntity<org.springframework.core.io.Resource> downloadEmployeeDocument(
			@PathVariable Long documentId, Principal principal, HttpServletRequest request) {
		EmployeeDocumentDownload download;
		try {
			download = employeeDocumentService.download(documentId);
		} catch (IllegalArgumentException e) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage(), e);
		}
		User user = requireProfileAccess(download.document().getEmployeeId(), principal);
		recordEmployeeAccess(user, download.document().getEmployeeId(), AuditActionType.VIEWED,
				"Downloaded employee " + documentTypeLabel(download.document().getDocumentType()) + ".", request);
		EmployeeDocumentDTO document = download.document();
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.contentType(MediaType.parseMediaType(download.contentType()))
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.attachment()
								.filename(document.getOriginalFilename(), StandardCharsets.UTF_8).build().toString())
				.body(download.resource());
	}

	// =====================================================
	// GET EMPLOYEE BY EMPLOYEE CODE
	// =====================================================

	@GetMapping("/code/{employeeCode}")
	public ResponseEntity<EmployeeDTO> getEmployeeByCode(@PathVariable String employeeCode, Principal principal) {
		User user = requireSignedInUser(principal);
		EmployeeDTO employee = employeeService.getEmployeeByCode(employeeCode);
		requireEmployeeScope(employee.getId(), user, employeeService.getAllEmployees());
		return ResponseEntity.ok(employee);
	}

	@GetMapping("/department/{departmentCode}")
	public ResponseEntity<List<EmployeeDTO>> getEmployeesByDepartment(@PathVariable String departmentCode,
			Principal principal) {
		log.info("Get employees by department code: {}", departmentCode);
		User user = requireSignedInUser(principal);
		List<EmployeeDTO> visible = applyEmployeeScope(user, employeeService.getAllEmployees()).stream()
				.filter(employee -> same(employee.getDepartmentCode(), departmentCode))
				.toList();
		return ResponseEntity.ok(visible);
	}

	private User requireProfileAccess(Long employeeId, Principal principal) {
		User user = requireSignedInUser(principal);
		requireEmployeeScope(employeeId, user, employeeService.getAllEmployees());
		return user;
	}

	private void requireEmployeeScope(Long employeeId, User user, List<EmployeeDTO> allEmployees) {
		if (findCurrentEmployeeId(user, user.getUsername()).filter(employeeId::equals).isPresent()) {
			return;
		}
		if (applyEmployeeScope(user, allEmployees).stream()
				.map(EmployeeDTO::getId)
				.noneMatch(employeeId::equals)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Employee record is outside your authorized organizational scope.");
		}
	}

	private User requireSignedInUser(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		}
		return userRepository.findByUsername(principal.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
	}

	private void recordEmployeeAccess(User user, Long employeeId, AuditActionType actionType, String details,
			HttpServletRequest request) {
		auditLogService.createAuditLog(AuditLogDTO.builder()
				.logCode("AUD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase())
				.userId(user.getId())
				.username(user.getUsername())
				.actionType(actionType)
				.entityType(AuditEntityType.EMPLOYEE)
				.entityId(employeeId)
				.ipAddress(request.getRemoteAddr())
				.userAgent(request.getHeader("User-Agent"))
				.details(details)
				.build());
	}

	private static String documentTypeLabel(EmployeeDocumentType documentType) {
		return documentType == EmployeeDocumentType.RESUME ? "resume" : "certification";
	}

	private List<EmployeeDTO> applyEmployeeScope(User user, List<EmployeeDTO> allEmployees) {
		if (canManageEmployeeProfiles(user) || hasRole(user, "OSM") || hasRole(user, "CEO")) {
			return allEmployees;
		}
		EmployeeDTO current = findCurrentEmployeeId(user, user.getUsername()).flatMap(id -> allEmployees.stream()
				.filter(employee -> id.equals(employee.getId())).findFirst()).orElse(null);
		if (current == null) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Your account is not linked to an employee profile.");
		}
		String title = normalize(current.getPositionJobTitle() + " " + current.getDesignationCode());
		if (title.contains("ceo") || title.contains("chief executive")) {
			return allEmployees;
		}
		if (hasRole(user, "VERTICAL_DIRECTOR") || hasRole(user, "DIRECTOR") || title.contains("director")) {
			if (!StringUtils.hasText(current.getVerticalCode())) {
				return List.of(current);
			}
			return allEmployees.stream()
					.filter(employee -> same(employee.getVerticalCode(), current.getVerticalCode()))
					.toList();
		}
		if (hasRole(user, "BOARD") || hasRole(user, "COMPANY_SECRETARY") || hasRole(user, "CS")) {
			return allEmployees.stream().filter(EmployeeController::isExecutiveLevel).toList();
		}
		boolean departmentManager = hasRole(user, "CHIEF") || title.contains("chief");
		boolean branchManager = hasRole(user, "BRANCH_MANAGER") || title.contains("branch manager");
		if (departmentManager && StringUtils.hasText(current.getDepartmentCode())) {
			return allEmployees.stream()
					.filter(employee -> same(employee.getDepartmentCode(), current.getDepartmentCode()))
					.toList();
		}
		if (branchManager && StringUtils.hasText(current.getBranchCode())) {
			return allEmployees.stream()
					.filter(employee -> same(employee.getBranchCode(), current.getBranchCode()))
					.toList();
		}
		if (hasRole(user, "SUPERVISOR") || departmentManager || branchManager) {
			return allEmployees.stream().filter(employee -> current.getId().equals(employee.getId())
					|| current.getId().equals(employee.getManagerId())).toList();
		}
		return List.of(current);
	}

	private boolean hasRole(User user, String expected) {
		return user.getUserRoles().stream().map(userRole -> userRole.getRole().getRoleName())
				.filter(java.util.Objects::nonNull)
				.map(role -> role.trim().toUpperCase(Locale.ROOT).replace(' ', '_'))
				.map(role -> role.startsWith("ROLE_") ? role.substring("ROLE_".length()) : role)
				.anyMatch(expected::equals);
	}

	private static boolean isExecutiveLevel(EmployeeDTO employee) {
		String title = normalize(employee.getPositionJobTitle() + " " + employee.getDesignationCode());
		return title.contains("ceo") || title.contains("director") || title.contains("chief");
	}

	private static List<EmployeeDTO> filterEmployees(List<EmployeeDTO> employees, EmployeeFilters filters) {
		return employees.stream()
				.filter(employee -> !StringUtils.hasText(filters.query())
						|| contains(employee.getEmployeeCode(), filters.query())
						|| contains(employee.getEmployeeName(), filters.query()))
				.filter(employee -> !StringUtils.hasText(filters.department())
						|| contains(employee.getDepartmentCode(), filters.department())
						|| contains(employee.getDepartment(), filters.department()))
				.filter(employee -> !StringUtils.hasText(filters.branch())
						|| contains(employee.getBranchCode(), filters.branch())
						|| contains(employee.getBranch(), filters.branch()))
				.filter(employee -> !StringUtils.hasText(filters.category())
						|| contains(employee.getEmployeeGroupName(), filters.category())
						|| contains(employee.getRoleBand(), filters.category()))
				.filter(employee -> !StringUtils.hasText(filters.status())
						|| contains(employee.getEmployeeStatus(), filters.status())
						|| employee.getEmploymentStatus() != null
								&& contains(employee.getEmploymentStatus().name(), filters.status()))
				.toList();
	}

	private static boolean contains(String value, String query) {
		return value != null && value.toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT));
	}

	private static boolean same(String first, String second) {
		return first != null && second != null && first.trim().equalsIgnoreCase(second.trim());
	}

	private static String normalize(String value) {
		return value == null ? "" : value.toLowerCase(Locale.ROOT).replace('_', ' ').trim();
	}

	private static String csvCell(String value) {
		if (value == null) {
			return "\"\"";
		}
		String safeValue = value;
		if (!safeValue.isEmpty() && "=+-@\t\r".indexOf(safeValue.charAt(0)) >= 0) {
			safeValue = "'" + safeValue;
		}
		return "\"" + safeValue.replace("\"", "\"\"") + "\"";
	}

	private Long resolveProfileEmployeeId(String pathId, Principal principal) {
		String normalizedId = pathId == null ? "" : pathId.replaceAll("(?i)%7B", "{")
				.replaceAll("(?i)%7D", "}").trim();
		if (!"{id}".equalsIgnoreCase(normalizedId)) {
			try {
				return Long.valueOf(normalizedId);
			} catch (NumberFormatException e) {
				throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee profile not found.", e);
			}
		}
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		}
		User user = userRepository.findByUsername(principal.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
		return findCurrentEmployeeId(user, principal.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
						"Your account is not linked to an employee profile."));
	}

	private java.util.Optional<Long> findCurrentEmployeeId(User user, String username) {
		List<EmployeeDTO> employees = employeeService.getAllEmployees();
		java.util.Optional<Long> employeeIdByCode = employees.stream()
				.filter(employee -> StringUtils.hasText(username) && employee.getEmployeeCode() != null
						&& employee.getEmployeeCode().equalsIgnoreCase(username.trim()))
				.map(EmployeeDTO::getId)
				.findFirst();
		if (employeeIdByCode.isPresent()) {
			return employeeIdByCode;
		}
		if (user.getEmailAddress() == null || user.getEmailAddress().isBlank()) {
			return java.util.Optional.empty();
		}
		return employees.stream()
				.filter(employee -> employee.getEmail() != null
						&& user.getEmailAddress().trim().equalsIgnoreCase(employee.getEmail().trim()))
				.map(EmployeeDTO::getId)
				.findFirst();
	}

	private boolean canManageEmployeeProfiles(User user) {
		return user.getUserRoles().stream()
				.map(userRole -> userRole.getRole().getRoleName())
				.filter(roleName -> roleName != null)
				.map(roleName -> roleName.trim().toUpperCase(java.util.Locale.ROOT).replace(' ', '_'))
				.map(roleName -> roleName.startsWith("ROLE_") ? roleName.substring("ROLE_".length()) : roleName)
				.anyMatch(roleName -> List.of("ADMIN", "HR_ADMIN", "HR_ADMINISTRATOR", "CHIEF_HR")
						.contains(roleName));
	}

	private String normalizeProfileTab(String tab) {
		return List.of("work", "resume", "certifications", "personal", "settings")
				.contains(tab == null ? "" : tab.toLowerCase(java.util.Locale.ROOT))
						? tab.toLowerCase(java.util.Locale.ROOT) : "work";
	}

	private record EmployeeFilters(String query, String department, String branch, String category, String status) {
	}

}
