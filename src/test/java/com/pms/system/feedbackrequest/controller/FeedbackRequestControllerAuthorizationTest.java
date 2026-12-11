package com.pms.system.feedbackrequest.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.security.Principal;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.feedback.service.Feedback360ReportService;
import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.menu.service.RoleMenuPermissionService;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.user.entity.Role;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

class FeedbackRequestControllerAuthorizationTest {

	@Test
	void employeesCannotOpenOrSubmitAnAdHocFeedbackRequest() {
		FeedbackRequestService requestService = mock(FeedbackRequestService.class);
		UserRepository userRepository = mock(UserRepository.class);
		FeedbackRequestController controller = new FeedbackRequestController(requestService,
				mock(Feedback360ReportService.class), mock(EmployeeRepository.class), userRepository,
				mock(RoleMenuPermissionService.class));
		User employee = new User();
		Role role = new Role();
		role.setRoleName("EMPLOYEE");
		employee.addRole(role);
		when(userRepository.findByUsername("employee")).thenReturn(Optional.of(employee));
		Principal principal = () -> "employee";

		ResponseStatusException formException = assertThrows(ResponseStatusException.class,
				() -> controller.showFeedbackRequestForm(new ExtendedModelMap(), principal));
		FeedbackRequestDTO request = new FeedbackRequestDTO();
		ResponseStatusException submitException = assertThrows(ResponseStatusException.class,
				() -> controller.saveFeedbackRequest(request, new BeanPropertyBindingResult(request, "request"),
						new ExtendedModelMap(), new RedirectAttributesModelMap(), principal));

		assertEquals(HttpStatus.FORBIDDEN, formException.getStatusCode());
		assertEquals(HttpStatus.FORBIDDEN, submitException.getStatusCode());
	}
}
