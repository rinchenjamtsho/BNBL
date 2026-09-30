package com.pms.system.pms.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import com.pms.system.pms.dto.DesignationDTO;
import com.pms.system.pms.entity.Designation;

@Mapper(componentModel = "spring")
public interface DesignationMapper {

	DesignationDTO toDto(Designation designation);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	Designation toEntity(DesignationDTO dto);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "createdBy", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	void updateEntityFromDto(DesignationDTO dto, @MappingTarget Designation designation);
}
