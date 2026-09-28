package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.DepartmentDTO;
import com.pms.system.pms.entity.Department;

@Mapper(componentModel = "spring")
public interface DepartmentMapper {

	DepartmentDTO toDTO(Department department);

	@Mapping(target = "id", ignore = true)
	Department toEntity(DepartmentDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	void updateEntity(DepartmentDTO dto, @MappingTarget Department department);
}
