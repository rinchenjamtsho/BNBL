package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.PerformancePlanDTO;
import com.pms.system.pms.entity.PerformancePlan;

@Mapper(componentModel = "spring")
public interface PerformancePlanMapper {

	@Mapping(target = "planCode", ignore = true)
	@Mapping(target = "employeeName", ignore = true)
	@Mapping(target = "performanceCycleName", ignore = true)
	PerformancePlanDTO toDTO(PerformancePlan entity);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	PerformancePlan toEntity(PerformancePlanDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	void updateEntity(PerformancePlanDTO dto, @MappingTarget PerformancePlan entity);
}
