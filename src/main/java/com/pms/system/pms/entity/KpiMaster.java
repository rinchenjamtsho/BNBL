package com.pms.system.pms.entity;

import com.pms.system.enums.MeasurementUnit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tbl_kpi_master", uniqueConstraints = {
		@UniqueConstraint(name = "uk_kpi_code", columnNames = "kpi_code") })
@Getter
@Setter
@NoArgsConstructor
public class KpiMaster {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "kpi_code", nullable = false, length = 30)
	private String kpiCode;

	@Column(name = "kpi_name", nullable = false, length = 150)
	private String kpiName;

	@Column(name = "description", length = 500)
	private String description;

	@Enumerated(EnumType.STRING)
	@Column(name = "measurement_unit", nullable = false, length = 30)
	private MeasurementUnit measurementUnit;

	@Column(name = "default_target")
	private Double defaultTarget;

	@Column(name = "default_weightage")
	private Double defaultWeightage;

	@Column(name = "active", nullable = false)
	private Boolean active = true;
	
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "department_id")
	private Department department;
	
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "bsc_perspective_id")
	private BscPerspective bscPerspective;
	
}
