package com.pms.system.user.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pms.system.enums.ApplicationStatus;

public class AdminActionDTO {
	
	@JsonProperty("applicationId")
	private Long applicationId;

	@JsonProperty("AdminActionStatus")
	private ApplicationStatus adminActionStatus;

	@JsonProperty("AdminRemarks")
	private String adminRemarks;

	public Long getApplicationId() {
		return applicationId;
	}

	public void setApplicationId(Long applicationId) {
		this.applicationId = applicationId;
	}

	public ApplicationStatus getAdminActionStatus() {
		return adminActionStatus;
	}

	public void setAdminActionStatus(ApplicationStatus adminActionStatus) {
		this.adminActionStatus = adminActionStatus;
	}

	public String getAdminRemarks() {
		return adminRemarks;
	}

	public void setAdminRemarks(String adminRemarks) {
		this.adminRemarks = adminRemarks;
	}
	
	
}
