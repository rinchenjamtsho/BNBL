package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.IntegrationLogDTO;
import com.pms.system.pms.entity.IntegrationLog;

@Mapper(componentModel = "spring")
public interface IntegrationLogMapper {

	IntegrationLogDTO toDTO(IntegrationLog entity);

	@Mapping(target = "id", ignore = true)
	IntegrationLog toEntity(IntegrationLogDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	void updateEntity(IntegrationLogDTO dto, @MappingTarget IntegrationLog entity);
}
