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
public class SystemConfigDTO {

	private Long id;

	private String configKey;

	private String configValue;

	private String description;

	private String configType;

	private Boolean isEncrypted;

	private Boolean active;

	private String createdAt;

	private String createdBy;
}
