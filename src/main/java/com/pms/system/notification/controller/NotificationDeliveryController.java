package com.pms.system.notification.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.enums.NotificationDeliveryStatus;
import com.pms.system.notification.service.NotificationEmailDeliveryService;
import com.pms.system.pms.repository.NotificationDeliveryRepository;

import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping("/notifications/deliveries")
@RequiredArgsConstructor
public class NotificationDeliveryController {

	private final NotificationDeliveryRepository deliveryRepository;
	private final NotificationEmailDeliveryService deliveryService;

	@GetMapping
	public String failedDeliveries(Model model) {
		model.addAttribute("deliveries",
				deliveryRepository.findByStatusOrderByUpdatedAtDesc(NotificationDeliveryStatus.FAILED));
		return "notification/email-delivery-failures";
	}

	@PostMapping("/{deliveryId}/retry")
	public String retryDelivery(@PathVariable Long deliveryId, RedirectAttributes redirectAttributes) {
		try {
			var delivery = deliveryService.retryDelivery(deliveryId);
			if (delivery.getStatus() == NotificationDeliveryStatus.SENT) {
				redirectAttributes.addFlashAttribute("successMessage", "Email delivery retried successfully.");
			} else {
				redirectAttributes.addFlashAttribute("errorMessage",
						"Email remains " + delivery.getStatus().name().toLowerCase()
								+ ". Review the failure details before retrying again.");
			}
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/notifications/deliveries";
	}
}
