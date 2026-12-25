package com.pms.system.menu.dto;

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
public class RoleMenuPermissionDTO {

	private Long id;

	// Role
	private Long roleId;
	private String roleName;

	// Menu
	private Long menuId;
	private String menuName;
	private String menuUrl;

	// Permissions
	@Builder.Default
	private Boolean canView = false;

	@Builder.Default
	private Boolean canCreate = false;

	@Builder.Default
	private Boolean canEdit = false;

	@Builder.Default
	private Boolean canDelete = false;

	@Builder.Default
	private Boolean canSubmit = false;

	@Builder.Default
	private Boolean canApprove = false;
}
