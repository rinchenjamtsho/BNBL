package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.PerformanceReviewDTO;
import com.pms.system.pms.entity.PerformanceReview;

@Mapper(componentModel = "spring")
public interface PerformanceReviewMapper {

	PerformanceReviewDTO toDTO(PerformanceReview entity);

	@Mapping(target = "id", ignore = true)
	PerformanceReview toEntity(PerformanceReviewDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	void updateEntity(PerformanceReviewDTO dto, @MappingTarget PerformanceReview entity);
}
