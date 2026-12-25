package com.pms.system.pms.mapper;

import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.pms.entity.FeedbackRequest;

@Mapper(componentModel = "spring")
public interface FeedbackRequestMapper {

	@Mapping(target = "reviewerIds", ignore = true)
	@Mapping(target = "assignedReviewerCount", ignore = true)
	@Mapping(target = "responsesReceived", ignore = true)
	@Mapping(target = "reviewerMixSummary", ignore = true)
	@Mapping(target = "selfAssessmentSubmitted", ignore = true)
	@Mapping(target = "completionStatus", ignore = true)
	@Mapping(target = "employeeName", ignore = true)
	@Mapping(target = "contextTitle", ignore = true)
	FeedbackRequestDTO toDTO(FeedbackRequest entity);

	@Mapping(target = "contextType", ignore = true)
	@Mapping(target = "contextId", ignore = true)
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	FeedbackRequest toEntity(FeedbackRequestDTO dto);

	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "contextType", ignore = true)
	@Mapping(target = "contextId", ignore = true)
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	@Mapping(target = "updatedBy", ignore = true)
	void updateEntity(FeedbackRequestDTO dto, @MappingTarget FeedbackRequest entity);
}
