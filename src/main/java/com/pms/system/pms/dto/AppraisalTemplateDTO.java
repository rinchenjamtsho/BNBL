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
public class AppraisalTemplateDTO {

	private Long id;

	private String templateCode;

	private String templateName;

	private String description;

	private Long employeeGroupId;

	private String employeeGroupName;

	private Boolean selfAssessmentRequired;

	private Boolean supervisorAssessmentRequired;

	private Boolean feedback360Required;

	private Boolean active;
}
