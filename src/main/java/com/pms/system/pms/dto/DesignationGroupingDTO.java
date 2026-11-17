package com.pms.system.pms.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class DesignationGroupingDTO {

	private Long id;

	@NotBlank(message = "Select a designation")
	private String designationCode;

	private String designationName;

	@NotNull(message = "Select a performance group")
	private Long employeeGroupId;

	private String groupCode;

	private String groupName;

	private Boolean active = true;
}
