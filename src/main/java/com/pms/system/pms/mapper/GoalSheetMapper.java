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

	@Mapping(target = "employeeCode", ignore = true)
	@Mapping(target = "employeeName", ignore = true)
	@Mapping(target = "employeeDesignation", ignore = true)
	@Mapping(target = "departmentName", ignore = true)
	@Mapping(target = "performanceCycleName", ignore = true)
	@Mapping(target = "performanceYear", ignore = true)
	@Mapping(target = "supervisorName", ignore = true)
	@Mapping(target = "supervisorDesignation", ignore = true)
	@Mapping(target = "supervisorDepartmentName", ignore = true)
	@Mapping(target = "approverName", ignore = true)
	@Mapping(target = "approverDesignation", ignore = true)
	@Mapping(target = "approverDepartmentName", ignore = true)
	@Mapping(target = "totalManualScore", ignore = true)
	@Mapping(target = "creatorName", ignore = true)
	@Mapping(target = "creatorDesignation", ignore = true)
	@Mapping(target = "creatorDepartmentName", ignore = true)
	@Mapping(target = "goals", ignore = true)
	GoalSheetDTO toDTO(GoalSheet entity);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "executiveSetterManaged", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	GoalSheet toEntity(GoalSheetDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "executiveSetterManaged", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	void updateEntity(GoalSheetDTO dto, @MappingTarget GoalSheet entity);
}
