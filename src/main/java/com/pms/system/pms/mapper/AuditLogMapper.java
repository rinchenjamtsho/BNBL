package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.AuditLogDTO;
import com.pms.system.pms.entity.AuditLog;


@Mapper(componentModel = "spring")
public interface AuditLogMapper {

	AuditLogDTO toDTO(AuditLog entity);

	@Mapping(target = "id", ignore = true)
	AuditLog toEntity(AuditLogDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	void updateEntity(AuditLogDTO dto, @MappingTarget AuditLog entity);
}
