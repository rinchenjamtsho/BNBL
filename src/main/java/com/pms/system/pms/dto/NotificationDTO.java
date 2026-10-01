package com.pms.system.pms.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationDTO {

	private Long id;

	private String notificationCode;

	private Long employeeId;

	private String employeeName;

	private String notificationType;

	private String subject;

	private String message;

	private String link;

	private Boolean isRead;

	private String readAt;

	private String priority;

	private String createdAt;
}
