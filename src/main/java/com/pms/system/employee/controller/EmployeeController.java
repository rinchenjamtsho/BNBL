package com.pms.system.employee.controller;

import java.security.Principal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.department.service.DepartmentService;
import com.pms.system.designation.service.DesignationService;
import com.pms.system.employee.dto.EmployeeDocumentDTO;
import com.pms.system.employee.dto.EmployeeDocumentDownload;
import com.pms.system.employee.enums.EmployeeDocumentType;
import com.pms.system.employee.service.EmployeeDocumentService;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.enums.EmploymentStatus;
import com.pms.system.master.service.DesignationGroupingService;
import com.pms.system.pms.dto.EmployeeDTO;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequiredArgsConstructor
@Controller
@RequestMapping("/employees")
public class EmployeeController {

	private final EmployeeService employeeService;
	private final DepartmentService departmentService;
	private final DesignationService designationService;
	private final DesignationGroupingService designationGroupingService;
	private final EmployeeDocumentService employeeDocumentService;
	private final UserRepository userRepository;

	// set the form to variable
	private static String DISPLAY_EMPLOYEE_FROM = "employee/employee-form";
	private static String DISPLAY_EMPLOYEE_LIST_FROM = "employee/employee-lst-form";

	// get the employee form
	@GetMapping("/employee-form")
	public String showEmployeeForm(Model model) {

		log.info("Displaying employee form");

		EmployeeDTO employee = new EmployeeDTO();
		model.addAttribute("employee", employee);

		loadEmployeeFormOptions(model);

		return DISPLAY_EMPLOYEE_FROM;
	}

	// =====================================================
	// CREATE EMPLOYEE
	// =====================================================

	@PostMapping("/save")
	public String saveEmployee(@Valid @ModelAttribute("employee") EmployeeDTO employeeDTO, BindingResult result,
			Model model, RedirectAttributes redirectAttributes) {

		log.info("Saving employee: {}", employeeDTO.getEmployeeCode());

		if (result.hasErrors()) {
			loadEmployeeFormOptions(model);
			redirectAttributes.addFlashAttribute("error", "There was some errot encountered, try again!.");
			return DISPLAY_EMPLOYEE_FROM;
		}

		try {
			if (employeeDTO.getId() == null) {
				employeeService.createEmployee(employeeDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Employee created successfully.");
			} else {
				employeeService.updateEmployee(employeeDTO.getId(), employeeDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Employee updated successfully.");
			}
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
			return employeeDTO.getId() == null ? "redirect:/employees/employee-form"
					: "redirect:/employees/edit/" + employeeDTO.getId();
		}

		return "redirect:/employees/employee-form";
	}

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
		model.addAttribute("canManageEmployeeProfiles", user != null && canManageEmployeeProfiles(user));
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

	@GetMapping("/edit/{id}")
	public String getEmployeeById(@PathVariable Long id, Model model) {

		log.info("Get employee by employee ID: {}", id);

		EmployeeDTO employee = employeeService.getEmployeeById(id);
		model.addAttribute("employee", employee);

		System.out.println("@@@Check the return date of Joining :" + employee.getDateOfJoining());

		loadEmployeeFormOptions(model);

		return DISPLAY_EMPLOYEE_FROM;
	}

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
		model.addAttribute("canEditEmployee", canManageEmployeeProfiles(user));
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

	// =====================================================
	// UPDATE EMPLOYEE
	// =====================================================

	@PutMapping("/{id}")
	public ResponseEntity<EmployeeDTO> updateEmployee(@PathVariable Long id, @RequestBody EmployeeDTO dto) {

		log.info("Updating employee id: {}", id);

		return ResponseEntity.ok(employeeService.updateEmployee(id, dto));
	}

	// =====================================================
	// DELETE / DEACTIVATE EMPLOYEE
	// =====================================================

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteEmployee(@PathVariable Long id) {

		log.info("Deleting employee id: {}", id);

		employeeService.deleteEmployee(id);

		return ResponseEntity.noContent().build();
	}

	// =====================================================
	// GET EMPLOYEES BY DEPARTMENT
	// =====================================================

	@GetMapping("/department/{departmentId}")
	public ResponseEntity<List<EmployeeDTO>> getEmployeesByDepartment(@PathVariable Long departmentId) {

		log.info("Get employee by Department ID");

		return ResponseEntity.ok(employeeService.getEmployeesByDepartment(departmentId));
	}

	private void loadEmployeeFormOptions(Model model) {
		model.addAttribute("departments", departmentService.getAllDepartments());
		model.addAttribute("designations", designationService.getAllDesignation());
		model.addAttribute("managers", employeeService.getAllEmployees());
		model.addAttribute("employmentStatuses", EmploymentStatus.values());
		Map<Long, String> designationGroupNames = designationGroupingService.getAll().stream()
				.filter(grouping -> Boolean.TRUE.equals(grouping.getActive()))
				.collect(Collectors.toMap( grouping -> grouping.getDesignationId(), grouping -> grouping.getGroupName()));
		model.addAttribute("designationGroupNames", designationGroupNames);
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
