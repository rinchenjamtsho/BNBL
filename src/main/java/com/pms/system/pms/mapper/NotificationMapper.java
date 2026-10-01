package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.entity.Notification;

@Mapper(componentModel = "spring")
public interface NotificationMapper {

	NotificationDTO toDTO(Notification entity);

	@Mapping(target = "id", ignore = true)
	Notification toEntity(NotificationDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	void updateEntity(NotificationDTO dto, @MappingTarget Notification entity);
}
