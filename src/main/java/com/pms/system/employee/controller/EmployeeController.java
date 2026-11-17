package com.pms.system.employee.controller;

import java.security.Principal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

import com.pms.system.employee.dto.EmployeeDocumentDTO;
import com.pms.system.employee.dto.EmployeeDocumentDownload;
import com.pms.system.employee.enums.EmployeeDocumentType;
import com.pms.system.employee.service.EmployeeDocumentService;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.enums.EmploymentStatus;
import com.pms.system.pms.dto.EmployeeDTO;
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
	private final UserRepository userRepository;

	// set the form to variable
	private static String DISPLAY_EMPLOYEE_LIST_FROM = "employee/employee-lst-form";

	// =====================================================
	// GET ALL EMPLOYEES
	// =====================================================

	@GetMapping("/all")
	public String showAllEmployees(Model model, Principal principal) {

		log.info("Show all the employee");

		// show all the employees
		List<EmployeeDTO> employees = employeeService.getAllEmployees();
		User user = principal == null ? null : userRepository.findByUsername(principal.getName()).orElse(null);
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
	// =====================================================
	// GET EMPLOYEE BY ID
	// =====================================================

	@GetMapping("/{id}/profile")
	public String showEmployeeProfile(@PathVariable String id, @RequestParam(defaultValue = "work") String tab,
			Model model, Principal principal) {
		Long employeeId = resolveProfileEmployeeId(id, principal);
		User user = requireProfileAccess(employeeId, principal);
		EmployeeDTO employee = employeeService.getEmployeeById(employeeId);
		List<EmployeeDTO> employees = employeeService.getAllEmployees();
		EmployeeDTO manager = employee.getManagerId() == null ? null
				: employees.stream().filter(candidate -> employee.getManagerId().equals(candidate.getId()))
						.findFirst().orElse(null);
		List<EmployeeDTO> directReports = employees.stream()
				.filter(candidate -> employeeId.equals(candidate.getManagerId()))
				.toList();

		model.addAttribute("employee", employee);
		model.addAttribute("manager", manager);
		model.addAttribute("directReports", directReports);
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
			@PathVariable Long documentId, Principal principal) {
		EmployeeDocumentDownload download;
		try {
			download = employeeDocumentService.download(documentId);
		} catch (IllegalArgumentException e) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage(), e);
		}
		requireProfileAccess(download.document().getEmployeeId(), principal);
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
	public ResponseEntity<EmployeeDTO> getEmployeeByCode(@PathVariable String employeeCode) {

		return ResponseEntity.ok(employeeService.getEmployeeByCode(employeeCode));
	}

	@GetMapping("/department/{departmentCode}")
	public ResponseEntity<List<EmployeeDTO>> getEmployeesByDepartment(@PathVariable String departmentCode) {

		log.info("Get employees by department code: {}", departmentCode);

		return ResponseEntity.ok(employeeService.getEmployeesByDepartment(departmentCode));
	}

	private User requireProfileAccess(Long employeeId, Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		}
		User user = userRepository.findByUsername(principal.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
		if (canManageEmployeeProfiles(user)) {
			return user;
		}
		if (!findCurrentEmployeeId(user, principal.getName()).filter(employeeId::equals).isPresent()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"You can only view and manage your own employee profile.");
		}
		return user;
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
				.filter(employee -> employee.getEmployeeCode() != null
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
				.anyMatch(roleName -> List.of("ADMIN", "HR_ADMIN", "HR_ADMINISTRATOR", "CHIEF_HR")
						.contains(roleName));
	}

	private String normalizeProfileTab(String tab) {
		return List.of("work", "resume", "certifications", "personal", "settings")
				.contains(tab == null ? "" : tab.toLowerCase(java.util.Locale.ROOT))
						? tab.toLowerCase(java.util.Locale.ROOT) : "work";
	}

}
