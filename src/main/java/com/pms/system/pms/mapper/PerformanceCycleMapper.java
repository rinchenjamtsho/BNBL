package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.PerformanceCycleDTO;
import com.pms.system.pms.entity.PerformanceCycle;

@Mapper(componentModel = "spring")
public interface PerformanceCycleMapper {

	PerformanceCycleDTO toDTO(PerformanceCycle entity);

	@Mapping(target = "id", ignore = true)
	PerformanceCycle toEntity(PerformanceCycleDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	void updateEntity(PerformanceCycleDTO dto, @MappingTarget PerformanceCycle entity);
}
