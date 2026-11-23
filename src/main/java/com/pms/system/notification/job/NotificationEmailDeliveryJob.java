package com.pms.system.notification.job;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.pms.system.notification.service.NotificationEmailDeliveryService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class NotificationEmailDeliveryJob {

	private final NotificationEmailDeliveryService deliveryService;

	@Scheduled(cron = "${pms.notifications.email-retry-cron:0 */5 * * * *}", zone = "${pms.reminders.zone:Asia/Thimphu}")
	public void processDueEmailDeliveries() {
		for (Long deliveryId : deliveryService.findDueDeliveryIds()) {
			deliveryService.processDueDelivery(deliveryId);
		}
	}
}
