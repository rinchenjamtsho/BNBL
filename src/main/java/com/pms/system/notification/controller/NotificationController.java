package com.pms.system.notification.controller;

import java.net.URI;
import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.notification.service.NotificationService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.employee.EmployeeIdentityResolver;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Controller
@RequiredArgsConstructor
@RequestMapping("/notifications")
public class NotificationController {

	private final NotificationService notificationService;
	private final UserRepository userRepository;
	private final EmployeeRepository employeeRepository;

	private static String DISPLAY_NOTIFICATION_FORM = "notification/notification-form";
	private static String DISPLAY_NOTIFICATION_LIST = "notification/notification-list";

	@GetMapping
	public String index() {
		return "redirect:/notifications/my";
	}

	@GetMapping("/my")
	public String myNotifications(Model model, Principal principal) {
		Employee employee = findCurrentEmployee(principal);
		List<NotificationDTO> notifications = employee == null ? List.of()
				: notificationService.getByEmployeeId(employee.getId());
		model.addAttribute("hasEmployeeProfile", employee != null);
		model.addAttribute("notifications", notifications);
		model.addAttribute("unreadNotificationCount", notifications.stream()
				.filter(notification -> !Boolean.TRUE.equals(notification.getIsRead()))
				.count());
		return "notification/my-notifications";
	}

	@PostMapping("/my/{id}/read")
	public String markMyNotificationRead(@PathVariable Long id, Principal principal) {
		Employee employee = getCurrentEmployee(principal);
		NotificationDTO notification = getMyNotification(id, employee);
		notificationService.markAsRead(id);
		return "redirect:/notifications/my";
	}

	@PostMapping("/my/{id}/open")
	public String openMyNotification(@PathVariable Long id, Principal principal, Model model) {
		Employee employee = getCurrentEmployee(principal);
		NotificationDTO notification = getMyNotification(id, employee);
		String target = getNotificationTarget(notification.getLink());
		if (!Boolean.TRUE.equals(notification.getIsRead())) {
			notificationService.markAsRead(id);
		}
		model.addAttribute("notificationTarget", target);
		model.addAttribute("unreadNotificationCount",
				notificationService.getUnreadNotifications(employee.getId()).size());
		return "notification/open-notification";
	}

	@PostMapping("/my/read-all")
	public String markMyNotificationsRead(Principal principal) {
		Employee employee = getCurrentEmployee(principal);
		notificationService.markAllAsRead(employee.getId());
		return "redirect:/notifications/my";
	}

	@GetMapping("/form")
	public String showNotificationForm(Model model, Principal principal) {
		requireAdmin(principal);
		log.info("Get the notification form");
		NotificationDTO notification = new NotificationDTO();
		model.addAttribute("notification", notification);
		return DISPLAY_NOTIFICATION_FORM;
	}

	@PostMapping("/save")
	public String saveNotification(@Valid @ModelAttribute("notification") NotificationDTO notificationDTO,
			BindingResult result, RedirectAttributes redirectAttributes, Principal principal) {
		requireAdmin(principal);

		if (result.hasErrors()) {
			log.info("error happened");
			redirectAttributes.addFlashAttribute("error", "There was some error encountered, try again!.");
			return DISPLAY_NOTIFICATION_FORM;
		}

		if (notificationDTO.getId() == null) {
			notificationService.createNotification(notificationDTO);
			redirectAttributes.addFlashAttribute("successMessage", "Notification created successfully.");
		} else {
			redirectAttributes.addFlashAttribute("error", "Notification update not supported.");
		}

		return "redirect:/notifications/form";
	}

	@GetMapping("/all")
	public String showAllNotifications(Model model, Principal principal) {
		requireAdmin(principal);
		log.info("Show all notifications");
		List<NotificationDTO> notifications = notificationService.getAllNotifications();
		model.addAttribute("notifications", notifications);
		return DISPLAY_NOTIFICATION_LIST;
	}

	@GetMapping("/edit/{id}")
	public String editNotification(@PathVariable Long id, Model model, Principal principal) {
		requireAdmin(principal);
		NotificationDTO notification = notificationService.getNotificationById(id);
		model.addAttribute("notification", notification);
		return DISPLAY_NOTIFICATION_FORM;
	}

	@GetMapping("/employee/{employeeId}")
	public ResponseEntity<List<NotificationDTO>> getByEmployeeId(@PathVariable Long employeeId, Principal principal) {
		requireOwnEmployeeId(employeeId, principal);
		return ResponseEntity.ok(notificationService.getByEmployeeId(employeeId));
	}

	@GetMapping("/unread/{employeeId}")
	public ResponseEntity<List<NotificationDTO>> getUnreadNotifications(@PathVariable Long employeeId, Principal principal) {
		requireOwnEmployeeId(employeeId, principal);
		return ResponseEntity.ok(notificationService.getUnreadNotifications(employeeId));
	}

	@GetMapping("/type/{notificationType}")
	public ResponseEntity<List<NotificationDTO>> getByNotificationType(@PathVariable String notificationType, Principal principal) {
		requireAdmin(principal);
		return ResponseEntity.ok(notificationService.getByNotificationType(notificationType));
	}

	@GetMapping("/priority/{priority}")
	public ResponseEntity<List<NotificationDTO>> getByPriority(@PathVariable String priority, Principal principal) {
		requireAdmin(principal);
		return ResponseEntity.ok(notificationService.getByPriority(priority));
	}

	@PatchMapping("/{id}/read")
	public ResponseEntity<Void> markAsRead(@PathVariable Long id, Principal principal) {
		log.info("Request to mark notification as read ID: {}", id);
		requireOwnEmployeeId(notificationService.getNotificationById(id).getEmployeeId(), principal);
		notificationService.markAsRead(id);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/employee/{employeeId}/read-all")
	public ResponseEntity<Void> markAllAsRead(@PathVariable Long employeeId, Principal principal) {
		log.info("Request to mark all notifications as read for employee ID: {}", employeeId);
		requireOwnEmployeeId(employeeId, principal);
		notificationService.markAllAsRead(employeeId);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteNotification(@PathVariable Long id, Principal principal) {
		log.info("Request to delete notification ID: {}", id);
		requireAdmin(principal);
		notificationService.deleteNotification(id);
		return ResponseEntity.noContent().build();
	}

	private Employee findCurrentEmployee(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to view notifications.");
		}
		User user = userRepository.findByUsername(principal.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
		return EmployeeIdentityResolver.resolve(employeeRepository, principal.getName(), user.getEmailAddress())
				.orElse(null);
	}

	private Employee getCurrentEmployee(Principal principal) {
		Employee employee = findCurrentEmployee(principal);
		if (employee == null) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account is not linked to an employee profile.");
		}
		return employee;
	}

	private NotificationDTO getMyNotification(Long id, Employee employee) {
		NotificationDTO notification = notificationService.getNotificationById(id);
		if (!employee.getId().equals(notification.getEmployeeId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only read your own notifications.");
		}
		return notification;
	}

	private String getNotificationTarget(String link) {
		if (link == null || link.isBlank()) {
			return "/notifications/my";
		}
		try {
			URI uri = URI.create(link.trim());
			if (uri.isAbsolute()) {
				String scheme = uri.getScheme();
				if (("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
						&& uri.getHost() != null && uri.getUserInfo() == null) {
					return uri.toASCIIString();
				}
			} else if (uri.getRawAuthority() == null && uri.getRawPath() != null
					&& uri.getRawPath().startsWith("/") && !uri.getRawPath().startsWith("//")
					&& !uri.getRawPath().contains("\\")) {
				return uri.toASCIIString();
			}
		} catch (IllegalArgumentException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The notification link is invalid.", e);
		}
		throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The notification link is invalid.");
	}

	private void requireOwnEmployeeId(Long employeeId, Principal principal) {
		if (!getCurrentEmployee(principal).getId().equals(employeeId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only access your own notifications.");
		}
	}

	private void requireAdmin(Principal principal) {
		if (principal == null || userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.noneMatch(role -> "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role)
						|| "APPROVER".equalsIgnoreCase(role) || "ROLE_APPROVER".equalsIgnoreCase(role))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator access is required.");
		}
	}
}
