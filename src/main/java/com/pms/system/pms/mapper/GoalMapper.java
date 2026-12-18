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

	@Mapping(target = "goalSheetTitle", ignore = true)
	@Mapping(target = "strategicObjectiveName", ignore = true)
	@Mapping(target = "okrName", ignore = true)
	@Mapping(target = "bscPerspectiveName", ignore = true)
	@Mapping(target = "achievementPercentage", ignore = true)
	@Mapping(target = "ratingDone", ignore = true)
	@Mapping(target = "selfRatingDone", ignore = true)
	@Mapping(target = "weightedScore", ignore = true)
	@Mapping(target = "assignedEmployeeName", ignore = true)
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
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "createdBy", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	@Mapping(target = "active", ignore = true)
	@Mapping(target = "tasks", ignore = true)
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
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "createdBy", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	@Mapping(target = "active", ignore = true)
	@Mapping(target = "tasks", ignore = true)
	void updateEntity(GoalDTO dto, @MappingTarget Goal entity);
}
