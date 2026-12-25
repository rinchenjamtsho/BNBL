package com.pms.system.pms.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import com.pms.system.pms.dto.EmployeeGroupDTO;
import com.pms.system.pms.entity.EmployeeGroup;

@Mapper(componentModel = "spring")
public interface EmployeeGroupMapper {

	EmployeeGroupDTO toDto(EmployeeGroup entity);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	EmployeeGroup toEntity(EmployeeGroupDTO dto);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	void updateEntityFromDto(EmployeeGroupDTO dto, @MappingTarget EmployeeGroup entity);

}
