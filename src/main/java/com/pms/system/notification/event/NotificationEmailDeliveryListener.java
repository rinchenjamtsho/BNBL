package com.pms.system.notification.event;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.pms.system.notification.service.NotificationEmailDeliveryService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class NotificationEmailDeliveryListener {

	private final NotificationEmailDeliveryService emailDeliveryService;

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void enqueueEmailDelivery(NotificationCreatedEvent event) {
		emailDeliveryService.enqueue(event.notification());
	}
}
