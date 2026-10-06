package com.pms.system.pms.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

import com.pms.system.pms.dto.TaskDTO;
import com.pms.system.pms.entity.Task;

@Mapper(componentModel = "spring")
public interface TaskMapper {

	TaskDTO toDTO(Task entity);

	Task toEntity(TaskDTO dto);

	void updateEntityFromDTO(TaskDTO dto, @MappingTarget Task entity);
}
