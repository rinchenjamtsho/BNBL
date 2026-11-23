package com.pms.system.notification.event;

import com.pms.system.pms.entity.Notification;

public record NotificationCreatedEvent(Notification notification) {
}
