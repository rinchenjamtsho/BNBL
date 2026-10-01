package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.RatingScaleDTO;
import com.pms.system.pms.entity.RatingScale;

@Mapper(componentModel = "spring")
public interface RatingScaleMapper {

	RatingScaleDTO toDTO(RatingScale entity);

	@Mapping(target = "id", ignore = true)
	RatingScale toEntity(RatingScaleDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	void updateEntity(RatingScaleDTO dto, @MappingTarget RatingScale entity);
}
