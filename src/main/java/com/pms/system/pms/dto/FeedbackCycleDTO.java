package com.pms.system.pms.dto;

import java.time.LocalDate;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class FeedbackCycleDTO {

	private Long id;
	private String cycleName;
	private Integer cycleYear;
	private LocalDate startDate;
	private LocalDate submissionDeadline;
	private String status;
	private String performanceCycleStatus;
}
