package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.OkrDTO;
import com.pms.system.pms.entity.Okr;

@Mapper(componentModel = "spring")
public interface OkrMapper {

	@Mapping(target = "strategicObjectiveName", ignore = true)
	@Mapping(target = "performanceCycleName", ignore = true)
	@Mapping(target = "departmentName", ignore = true)
	OkrDTO toDTO(Okr entity);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "createdBy", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	Okr toEntity(OkrDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "createdBy", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	void updateEntity(OkrDTO dto, @MappingTarget Okr entity);
}
