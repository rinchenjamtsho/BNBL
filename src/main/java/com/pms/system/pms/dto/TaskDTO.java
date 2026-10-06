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
public class TaskDTO {

	private Long id;

	private String taskTitle;

	private String taskDetail;

	private String supportingDocument;

	private String supportingDocumentPath;

	private Double completionPercentage;

	private Long goalId;
}
