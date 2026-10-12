package com.pms.system.pms.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.pms.system.pms.dto.DesignationGroupingDTO;
import com.pms.system.pms.entity.DesignationGrouping;

@Mapper(componentModel = "spring")
public interface DesignationGroupingMapper {

	@Mapping(target = "designationId", source = "designation.id")
	@Mapping(target = "designationCode", source = "designation.designationCode")
	@Mapping(target = "designationName", source = "designation.designationName")
	@Mapping(target = "employeeGroupId", source = "employeeGroup.id")
	@Mapping(target = "groupCode", source = "employeeGroup.groupCode")
	@Mapping(target = "groupName", source = "employeeGroup.groupName")
	DesignationGroupingDTO toDto(DesignationGrouping entity);
}
