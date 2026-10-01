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

	OkrDTO toDTO(Okr entity);

	@Mapping(target = "id", ignore = true)
	Okr toEntity(OkrDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	void updateEntity(OkrDTO dto, @MappingTarget Okr entity);
}
