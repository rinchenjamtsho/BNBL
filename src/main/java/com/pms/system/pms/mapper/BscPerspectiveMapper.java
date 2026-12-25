package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.BscPerspectiveDTO;
import com.pms.system.pms.entity.BscPerspective;

@Mapper(componentModel = "spring")
public interface BscPerspectiveMapper {

	BscPerspectiveDTO toDTO(BscPerspective entity);

	@Mapping(target = "id", ignore = true)
	BscPerspective toEntity(BscPerspectiveDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	void updateEntity(BscPerspectiveDTO dto, @MappingTarget BscPerspective entity);
}
