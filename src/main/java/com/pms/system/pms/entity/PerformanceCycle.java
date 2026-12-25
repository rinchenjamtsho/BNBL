package com.pms.system.pms.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.pms.system.enums.CycleStatus;
import com.pms.system.enums.AppraisalCycleType;
import com.pms.system.enums.PerformanceCycleStatus;

import jakarta.persistence.Column;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tbl_performance_cycle")
public class PerformanceCycle {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "cycle_code", nullable = false, unique = true, length = 30)
	private String cycleCode;

	@Column(name = "cycle_name", nullable = false, length = 150)
	private String cycleName;

	@Convert(converter = com.pms.system.pms.converter.AppraisalCycleTypeConverter.class)
	@Column(name = "cycle_type", length = 30)
	private AppraisalCycleType cycleType;

	@Column(name = "performance_year", nullable = false)
	private Integer performanceYear;

	@Column(name = "start_date", nullable = false)
	private LocalDate startDate;

	@Column(name = "end_date", nullable = false)
	private LocalDate endDate;

	@Column(name = "planning_start_date")
	private LocalDate planningStartDate;

	@Column(name = "planning_end_date")
	private LocalDate planningEndDate;

	@Column(name = "mid_year_start_date")
	private LocalDate midYearStartDate;

	@Column(name = "mid_year_end_date")
	private LocalDate midYearEndDate;

	@Column(name = "appraisal_start_date")
	private LocalDate appraisalStartDate;

	@Column(name = "appraisal_end_date")
	private LocalDate appraisalEndDate;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "tbl_performance_cycle_appraisal_period",
			joinColumns = @JoinColumn(name = "performance_cycle_id"))
	@OrderColumn(name = "period_order")
	private List<PerformanceCycleAppraisalPeriod> appraisalPeriods = new ArrayList<>();

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 30)
	private PerformanceCycleStatus status;

	@Column(name = "annual_360_status", length = 30)
	private String annual360Status;

	@Column(name = "active", nullable = false)
	private Boolean active = true;

	@Column(name = "created_at", updatable = false)
	private LocalDateTime createdAt;

	@Column(name = "created_by", updatable = false, length = 100)
	private String createdBy;

	@Column(name = "updated_at")
	private LocalDateTime updatedAt;

	@Column(name = "updated_by", length = 100)
	private String updatedBy;

	@PrePersist
	protected void onCreate() {
		createdAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}

	@PreUpdate
	protected void onUpdate() {
		updatedAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
	}

}
