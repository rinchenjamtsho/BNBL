package com.pms.system.employee.controller;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.department.service.DepartmentService;
import com.pms.system.designation.service.DesignationService;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.enums.EmploymentStatus;
import com.pms.system.master.service.DesignationGroupingService;
import com.pms.system.pms.dto.EmployeeDTO;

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
	public String showAllEmployees(Model model) {

		log.info("Show all the employee");

		// show all the employees
		List<EmployeeDTO> employees = employeeService.getAllEmployees();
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

}
