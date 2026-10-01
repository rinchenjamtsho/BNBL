package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.KeyResultDTO;
import com.pms.system.pms.entity.KeyResult;

@Mapper(componentModel = "spring")
public interface KeyResultMapper {

	KeyResultDTO toDTO(KeyResult entity);

	@Mapping(target = "id", ignore = true)
	KeyResult toEntity(KeyResultDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	void updateEntity(KeyResultDTO dto, @MappingTarget KeyResult entity);
}
