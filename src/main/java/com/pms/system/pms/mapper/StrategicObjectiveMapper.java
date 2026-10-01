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

	StrategicObjectiveDTO toDTO(StrategicObjective entity);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "bscPerspective", ignore = true)
	StrategicObjective toEntity(StrategicObjectiveDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "bscPerspective", ignore = true)
	void updateEntity(StrategicObjectiveDTO dto, @MappingTarget StrategicObjective entity);
}
