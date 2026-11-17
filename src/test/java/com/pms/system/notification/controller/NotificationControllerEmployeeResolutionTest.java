package com.pms.system.notification.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

class NotificationControllerEmployeeResolutionTest {

	@Test
	void loadsSetterNotificationsByLoginIdWhenAccountEmailDiffersFromDirectory() {
		NotificationService notificationService = mock(NotificationService.class);
		UserRepository userRepository = mock(UserRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		NotificationController controller = new NotificationController(
				notificationService, userRepository, employeeRepository);

		User user = new User();
		user.setEmailAddress("old.address@example.com");
		when(userRepository.findByUsername("EMP001")).thenReturn(Optional.of(user));
		Employee employee = new Employee();
		employee.setId(42L);
		when(employeeRepository.findByEmployeeCodeIgnoreCase("EMP001")).thenReturn(Optional.of(employee));
		when(notificationService.getByEmployeeId(42L)).thenReturn(List.of(new NotificationDTO()));

		ExtendedModelMap model = new ExtendedModelMap();
		String view = controller.myNotifications(model, () -> "EMP001");

		assertEquals("notification/my-notifications", view);
		assertEquals(Boolean.TRUE, model.getAttribute("hasEmployeeProfile"));
		assertEquals(1, ((List<?>) model.getAttribute("notifications")).size());
		verify(employeeRepository, never()).findByEmailIgnoreCase("old.address@example.com");
	}
}
