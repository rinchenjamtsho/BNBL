package com.pms.system.menu.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import com.pms.system.menu.dto.RoleMenuPermissionDTO;
import com.pms.system.menu.entity.RoleMenuPermission;

@Mapper(componentModel = "spring")
public interface RoleMenuPermissionMapper {

	@Mapping(source = "role.roleId", target = "roleId")
	@Mapping(source = "role.roleName", target = "roleName")
	@Mapping(source = "menu.id", target = "menuId")
	@Mapping(source = "menu.menuName", target = "menuName")
	@Mapping(source = "menu.menuUrl", target = "menuUrl")
	RoleMenuPermissionDTO toDto(RoleMenuPermission entity);

	@Mapping(target = "role", ignore = true)
	@Mapping(target = "menu", ignore = true)
	RoleMenuPermission toEntity(RoleMenuPermissionDTO dto);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "role", ignore = true)
	@Mapping(target = "menu", ignore = true)
	void updateEntity(RoleMenuPermissionDTO dto, @MappingTarget RoleMenuPermission entity);
}
