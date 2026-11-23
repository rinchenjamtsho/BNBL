package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.entity.Goal;

@Mapper(componentModel = "spring")
public interface GoalMapper {

	GoalDTO toDTO(Goal entity);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "ratingScaleId", ignore = true)
	@Mapping(target = "selfRatingScaleId", ignore = true)
	@Mapping(target = "selfFeedback", ignore = true)
	@Mapping(target = "employeeReviewStatus", ignore = true)
	@Mapping(target = "employeeReviewComments", ignore = true)
	@Mapping(target = "employeeReviewedAt", ignore = true)
	@Mapping(target = "employeeCompletionSavedAt", ignore = true)
	@Mapping(target = "versionNumber", ignore = true)
	@Mapping(target = "revisionHistory", ignore = true)
	Goal toEntity(GoalDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "ratingScaleId", ignore = true)
	@Mapping(target = "selfRatingScaleId", ignore = true)
	@Mapping(target = "selfFeedback", ignore = true)
	@Mapping(target = "employeeReviewStatus", ignore = true)
	@Mapping(target = "employeeReviewComments", ignore = true)
	@Mapping(target = "employeeReviewedAt", ignore = true)
	@Mapping(target = "employeeCompletionSavedAt", ignore = true)
	@Mapping(target = "versionNumber", ignore = true)
	@Mapping(target = "revisionHistory", ignore = true)
	void updateEntity(GoalDTO dto, @MappingTarget Goal entity);
}
