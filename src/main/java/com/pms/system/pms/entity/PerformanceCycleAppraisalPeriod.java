package com.pms.system.pms.entity;

import java.time.LocalDate;

import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Embeddable
public class PerformanceCycleAppraisalPeriod {

	private LocalDate startDate;

	private LocalDate endDate;
}
