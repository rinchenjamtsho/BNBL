package com.pms.system.pms.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

import com.pms.system.pms.dto.DesignationDTO;
import com.pms.system.pms.entity.Designation;

@Mapper(componentModel = "spring")
public interface DesignationMapper {

	// Entity -> DTO
	DesignationDTO toDto(Designation designation);

	// DTO -> Entity
	Designation toEntity(DesignationDTO designationDTO);

	// Update existing Entity from DTO
	void updateEntityFromDto(DesignationDTO designationDTO, @MappingTarget Designation designation);
}
