package com.pms.system.menu.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RoleMenuPermissionFormDTO {

	private Long roleId;

	private List<RoleMenuPermissionDTO> permissions = new ArrayList<>();

}
