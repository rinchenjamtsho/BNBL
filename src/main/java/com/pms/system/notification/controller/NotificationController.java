package com.pms.system.notification.controller;

import java.util.List;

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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.NotificationDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Controller
@RequiredArgsConstructor
@RequestMapping("/notifications")
public class NotificationController {

	private final NotificationService notificationService;

	private static String DISPLAY_NOTIFICATION_FORM = "notification/notification-form";
	private static String DISPLAY_NOTIFICATION_LIST = "notification/notification-list";

	@GetMapping
	public String index() {
		return "redirect:/notifications/all";
	}

	@GetMapping("/form")
	public String showNotificationForm(Model model) {
		log.info("Get the notification form");
		NotificationDTO notification = new NotificationDTO();
		model.addAttribute("notification", notification);
		return DISPLAY_NOTIFICATION_FORM;
	}

	@PostMapping("/save")
	public String saveNotification(@Valid @ModelAttribute("notification") NotificationDTO notificationDTO,
			BindingResult result, RedirectAttributes redirectAttributes) {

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
	public String showAllNotifications(Model model) {
		log.info("Show all notifications");
		List<NotificationDTO> notifications = notificationService.getAllNotifications();
		model.addAttribute("notifications", notifications);
		return DISPLAY_NOTIFICATION_LIST;
	}

	@GetMapping("/edit/{id}")
	public String editNotification(@PathVariable Long id, Model model) {
		NotificationDTO notification = notificationService.getNotificationById(id);
		model.addAttribute("notification", notification);
		return DISPLAY_NOTIFICATION_FORM;
	}

	@GetMapping("/employee/{employeeId}")
	public ResponseEntity<List<NotificationDTO>> getByEmployeeId(@PathVariable Long employeeId) {
		return ResponseEntity.ok(notificationService.getByEmployeeId(employeeId));
	}

	@GetMapping("/unread/{employeeId}")
	public ResponseEntity<List<NotificationDTO>> getUnreadNotifications(@PathVariable Long employeeId) {
		return ResponseEntity.ok(notificationService.getUnreadNotifications(employeeId));
	}

	@GetMapping("/type/{notificationType}")
	public ResponseEntity<List<NotificationDTO>> getByNotificationType(@PathVariable String notificationType) {
		return ResponseEntity.ok(notificationService.getByNotificationType(notificationType));
	}

	@GetMapping("/priority/{priority}")
	public ResponseEntity<List<NotificationDTO>> getByPriority(@PathVariable String priority) {
		return ResponseEntity.ok(notificationService.getByPriority(priority));
	}

	@PatchMapping("/{id}/read")
	public ResponseEntity<Void> markAsRead(@PathVariable Long id) {
		log.info("Request to mark notification as read ID: {}", id);
		notificationService.markAsRead(id);
		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/employee/{employeeId}/read-all")
	public ResponseEntity<Void> markAllAsRead(@PathVariable Long employeeId) {
		log.info("Request to mark all notifications as read for employee ID: {}", employeeId);
		notificationService.markAllAsRead(employeeId);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteNotification(@PathVariable Long id) {
		log.info("Request to delete notification ID: {}", id);
		notificationService.deleteNotification(id);
		return ResponseEntity.noContent().build();
	}
}
