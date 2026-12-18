package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.AppraisalTemplateDTO;
import com.pms.system.pms.entity.AppraisalTemplate;

@Mapper(componentModel = "spring")
public interface AppraisalTemplateMapper {

	@Mapping(target = "employeeGroupName", ignore = true)
	AppraisalTemplateDTO toDTO(AppraisalTemplate entity);

	@Mapping(target = "id", ignore = true)
	AppraisalTemplate toEntity(AppraisalTemplateDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	void updateEntity(AppraisalTemplateDTO dto, @MappingTarget AppraisalTemplate entity);
}
