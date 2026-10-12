package com.pms.system.pms.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class DesignationGroupingDTO {

	private Long id;

	@NotNull(message = "Select a designation")
	private Long designationId;

	private String designationCode;

	private String designationName;

	@NotNull(message = "Select a performance group")
	private Long employeeGroupId;

	private String groupCode;

	private String groupName;

	private Boolean active = true;
}
