package com.pms.system.pms.dto;

<<<<<<< HEAD
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.pms.system.enums.PerformanceCycleStatus;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
=======
import com.pms.system.enums.PerformanceCycleStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
>>>>>>> 73a3438821bbf49bbbc113b9997ae247a0102f2e
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
<<<<<<< HEAD
=======
@AllArgsConstructor
@Builder
>>>>>>> 73a3438821bbf49bbbc113b9997ae247a0102f2e
public class PerformanceCycleDTO {

	private Long id;

<<<<<<< HEAD
	@NotBlank(message = "Cycle code is required")
	@Size(max = 30, message = "Cycle code must not exceed 30 characters")
	private String cycleCode;

	@NotBlank(message = "Cycle name is required")
	@Size(max = 150, message = "Cycle name must not exceed 150 characters")
	private String cycleName;

	@NotNull(message = "Performance year is required")
	private Integer performanceYear;

	@NotNull(message = "Start date is required")
	private LocalDate startDate;

	@NotNull(message = "End date is required")
	private LocalDate endDate;

	// Goal Planning Period
	private LocalDate planningStartDate;

	private LocalDate planningEndDate;

	// Mid-Year Review Period
	private LocalDate midYearStartDate;

	private LocalDate midYearEndDate;

	// Final Appraisal Period
	private LocalDate appraisalStartDate;

	private LocalDate appraisalEndDate;

	@NotNull(message = "Performance cycle status is required")
	private PerformanceCycleStatus status;

	private Boolean active = true;

	private LocalDateTime createdAt;

	private String createdBy;

	private LocalDateTime updatedAt;

	private String updatedBy;
	
}
=======
	private String cycleCode;

	private String cycleName;

	private Integer performanceYear;

	private String startDate;

	private String endDate;

	private String planningStartDate;

	private String planningEndDate;

	private String midYearStartDate;

	private String midYearEndDate;

	private String appraisalStartDate;

	private String appraisalEndDate;

	private PerformanceCycleStatus status;

	private Boolean active;
}
>>>>>>> 73a3438821bbf49bbbc113b9997ae247a0102f2e
