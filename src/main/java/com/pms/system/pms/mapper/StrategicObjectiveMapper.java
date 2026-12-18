package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.StrategicObjectiveDTO;
import com.pms.system.pms.entity.StrategicObjective;

@Mapper(componentModel = "spring")
public interface StrategicObjectiveMapper {

	@Mapping(target = "bscPerspectiveId", ignore = true)
	@Mapping(target = "bscPerspectiveName", ignore = true)
	@Mapping(target = "parentObjectiveName", ignore = true)
	@Mapping(target = "performanceCycleName", ignore = true)
	StrategicObjectiveDTO toDTO(StrategicObjective entity);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "bscPerspective", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "createdBy", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	StrategicObjective toEntity(StrategicObjectiveDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "bscPerspective", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "createdBy", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	void updateEntity(StrategicObjectiveDTO dto, @MappingTarget StrategicObjective entity);
}
