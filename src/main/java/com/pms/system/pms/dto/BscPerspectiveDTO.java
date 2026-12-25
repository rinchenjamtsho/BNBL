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
public class BscPerspectiveDTO {

	private Long id;

	private String perspectiveCode;

	private String perspectiveName;

	private String description;

	private Integer displayOrder;

	private Boolean active;
}
