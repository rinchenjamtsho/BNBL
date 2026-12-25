package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.PerformanceReviewDTO;
import com.pms.system.pms.entity.PerformanceReview;

@Mapper(componentModel = "spring")
public interface PerformanceReviewMapper {

	@Mapping(target = "ratingHistory", ignore = true)
	@Mapping(target = "employeeId", ignore = true)
	@Mapping(target = "supervisorId", ignore = true)
	@Mapping(target = "performancePlanTitle", ignore = true)
	@Mapping(target = "appraisalTemplateName", ignore = true)
	PerformanceReviewDTO toDTO(PerformanceReview entity);

	@Mapping(target = "id", ignore = true)
	@Mapping(target = "convergedRating", ignore = true)
	@Mapping(target = "convergenceFinalizedAt", ignore = true)
	@Mapping(target = "convergenceFinalizedBy", ignore = true)
	@Mapping(target = "finalScore", ignore = true)
	@Mapping(target = "status", ignore = true)
	@Mapping(target = "selfRating", ignore = true)
	@Mapping(target = "managerRating", ignore = true)
	@Mapping(target = "employeeComments", ignore = true)
	@Mapping(target = "managerComments", ignore = true)
	@Mapping(target = "osmComments", ignore = true)
	@Mapping(target = "hrChiefComments", ignore = true)
	@Mapping(target = "corporateScore", ignore = true)
	@Mapping(target = "individualGoalsheetScore", ignore = true)
	@Mapping(target = "feedback360Score", ignore = true)
	@Mapping(target = "feedback360WeightPercent", ignore = true)
	@Mapping(target = "employeeSignedOffAt", ignore = true)
	@Mapping(target = "employeeSignedOffBy", ignore = true)
	@Mapping(target = "supervisorSignedOffAt", ignore = true)
	@Mapping(target = "supervisorSignedOffBy", ignore = true)
	@Mapping(target = "finalRatingReleasedAt", ignore = true)
	@Mapping(target = "finalRatingReleasedBy", ignore = true)
	@Mapping(target = "individualWeightPercent", ignore = true)
	@Mapping(target = "corporateWeightPercent", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	PerformanceReview toEntity(PerformanceReviewDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "convergedRating", ignore = true)
	@Mapping(target = "convergenceFinalizedAt", ignore = true)
	@Mapping(target = "convergenceFinalizedBy", ignore = true)
	@Mapping(target = "finalScore", ignore = true)
	@Mapping(target = "status", ignore = true)
	@Mapping(target = "selfRating", ignore = true)
	@Mapping(target = "managerRating", ignore = true)
	@Mapping(target = "employeeComments", ignore = true)
	@Mapping(target = "managerComments", ignore = true)
	@Mapping(target = "osmComments", ignore = true)
	@Mapping(target = "hrChiefComments", ignore = true)
	@Mapping(target = "corporateScore", ignore = true)
	@Mapping(target = "individualGoalsheetScore", ignore = true)
	@Mapping(target = "feedback360Score", ignore = true)
	@Mapping(target = "feedback360WeightPercent", ignore = true)
	@Mapping(target = "employeeSignedOffAt", ignore = true)
	@Mapping(target = "employeeSignedOffBy", ignore = true)
	@Mapping(target = "supervisorSignedOffAt", ignore = true)
	@Mapping(target = "supervisorSignedOffBy", ignore = true)
	@Mapping(target = "finalRatingReleasedAt", ignore = true)
	@Mapping(target = "finalRatingReleasedBy", ignore = true)
	@Mapping(target = "individualWeightPercent", ignore = true)
	@Mapping(target = "corporateWeightPercent", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	void updateEntity(PerformanceReviewDTO dto, @MappingTarget PerformanceReview entity);
}
