package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.FeedbackDTO;
import com.pms.system.pms.entity.Feedback;

@Mapper(componentModel = "spring")
public interface FeedbackMapper {

	@Mapping(target = "employeeName", ignore = true)
	@Mapping(target = "reviewerName", ignore = true)
	@Mapping(target = "goalSheetTitle", ignore = true)
	@Mapping(target = "goalTitle", ignore = true)
	@Mapping(target = "notificationPriority", ignore = true)
	@Mapping(target = "questionnaireAnswers", ignore = true)
	FeedbackDTO toDTO(Feedback entity);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	Feedback toEntity(FeedbackDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	void updateEntity(FeedbackDTO dto, @MappingTarget Feedback entity);
}
