package com.pms.system.pms.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import com.pms.system.pms.dto.TaskDTO;
import com.pms.system.pms.entity.Task;

@Mapper(componentModel = "spring")
public interface TaskMapper {

	TaskDTO toDTO(Task entity);

	@Mapping(target = "goal", ignore = true)
	@Mapping(target = "active", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "createdBy", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	Task toEntity(TaskDTO dto);

	@Mapping(target = "goal", ignore = true)
	@Mapping(target = "active", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "createdBy", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	void updateEntityFromDTO(TaskDTO dto, @MappingTarget Task entity);
}
