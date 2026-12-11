package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.entity.GoalSheet;

@Mapper(componentModel = "spring")
public interface GoalSheetMapper {

	GoalSheetDTO toDTO(GoalSheet entity);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "executiveSetterManaged", ignore = true)
	GoalSheet toEntity(GoalSheetDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "executiveSetterManaged", ignore = true)
	void updateEntity(GoalSheetDTO dto, @MappingTarget GoalSheet entity);
}
