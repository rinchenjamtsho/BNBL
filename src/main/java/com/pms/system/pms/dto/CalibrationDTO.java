package com.pms.system.pms.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.pms.system.enums.CalibrationStatus;
import com.pms.system.enums.PerformanceRating;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalibrationDTO {

	private Long id;

	private Long ratingId;

	private BigDecimal originalScore;

	private BigDecimal calibratedScore;

	private PerformanceRating originalRating;

	private PerformanceRating calibratedRating;

	private String calibrationRemarks;

	private CalibrationStatus status;

	private LocalDateTime calibratedAt;

	private String calibratedBy;

	private LocalDateTime approvedAt;

	private String approvedBy;
}
