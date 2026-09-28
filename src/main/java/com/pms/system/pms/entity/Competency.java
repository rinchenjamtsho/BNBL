package com.pms.system.pms.entity;

import java.math.BigDecimal;

import com.pms.system.enums.CompetencyType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tbl_competency", uniqueConstraints = {
		@UniqueConstraint(name = "uk_competency_code", columnNames = "competency_code") })
public class Competency {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "competency_code", nullable = false, length = 30)
	private String competencyCode;

	@Column(name = "competency_name", nullable = false, length = 150)
	private String competencyName;

	@Column(name = "description", length = 500)
	private String description;

	@Enumerated(EnumType.STRING)
	@Column(name = "competency_type", length = 30)
	private CompetencyType competencyType;

	@Column(name = "default_weightage", precision = 5, scale = 2)
	private BigDecimal defaultWeightage;

	@Column(name = "active", nullable = false)
	private Boolean active = true;
}
