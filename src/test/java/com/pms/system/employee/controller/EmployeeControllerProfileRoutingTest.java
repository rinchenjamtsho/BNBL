package com.pms.system.employee.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import com.pms.system.department.service.DepartmentService;
import com.pms.system.designation.service.DesignationService;
import com.pms.system.employee.dto.EmployeeDocumentDTO;
import com.pms.system.employee.enums.EmployeeDocumentType;
import com.pms.system.employee.service.EmployeeDocumentService;
import com.pms.system.employee.service.EmployeeService;
import com.pms.system.master.service.DesignationGroupingService;
import com.pms.system.pms.dto.EmployeeDTO;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

class EmployeeControllerProfileRoutingTest {

	@Test
	void resolvesUnexpandedIdPlaceholderToSignedInEmployeesProfile() {
		EmployeeService employeeService = mock(EmployeeService.class);
		EmployeeDocumentService documentService = mock(EmployeeDocumentService.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeController controller = new EmployeeController(employeeService, mock(DepartmentService.class),
				mock(DesignationService.class), mock(DesignationGroupingService.class), documentService, userRepository);

		User user = new User();
		user.setEmailAddress("outdated-email@example.com");
		when(userRepository.findByUsername("employee01")).thenReturn(Optional.of(user));
		EmployeeDTO employee = new EmployeeDTO();
		employee.setId(42L);
		employee.setEmail("employee@example.com");
		employee.setEmployeeCode("EMPLOYEE01");
		employee.setEmployeeName("Example Employee");
		when(employeeService.getAllEmployees()).thenReturn(List.of(employee));
		when(employeeService.getEmployeeById(42L)).thenReturn(employee);
		when(documentService.getDocuments(42L, EmployeeDocumentType.RESUME)).thenReturn(List.<EmployeeDocumentDTO>of());
		when(documentService.getDocuments(42L, EmployeeDocumentType.CERTIFICATION))
				.thenReturn(List.<EmployeeDocumentDTO>of());

		ExtendedModelMap model = new ExtendedModelMap();
		String view = controller.showEmployeeProfile("{id}", "work", model, () -> "employee01");

		assertEquals("employee/employee-profile", view);
		assertEquals(employee, model.getAttribute("employee"));
	}
}
