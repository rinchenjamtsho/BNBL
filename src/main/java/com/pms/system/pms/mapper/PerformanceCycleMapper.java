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

	@Mapping(target = "appraisalPeriods", ignore = true)
	PerformanceCycleDTO toDTO(PerformanceCycle entity);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "createdBy", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	@Mapping(target = "appraisalPeriods", ignore = true)
	@Mapping(target = "annual360Status", ignore = true)
	PerformanceCycle toEntity(PerformanceCycleDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "createdBy", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	@Mapping(target = "appraisalPeriods", ignore = true)
	@Mapping(target = "annual360Status", ignore = true)
	void updateEntity(PerformanceCycleDTO dto, @MappingTarget PerformanceCycle entity);
}
