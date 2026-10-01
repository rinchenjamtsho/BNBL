package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.PerformanceCheckInDTO;
import com.pms.system.pms.entity.PerformanceCheckIn;

@Mapper(componentModel = "spring")
public interface PerformanceCheckInMapper {

	PerformanceCheckInDTO toDTO(PerformanceCheckIn entity);

	@Mapping(target = "id", ignore = true)
	PerformanceCheckIn toEntity(PerformanceCheckInDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	void updateEntity(PerformanceCheckInDTO dto, @MappingTarget PerformanceCheckIn entity);
}
