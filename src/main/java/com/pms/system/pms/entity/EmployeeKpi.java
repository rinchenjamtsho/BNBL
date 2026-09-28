package com.pms.system.pms.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.pms.system.enums.KpiStatus;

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
@Table(name = "tbl_employee_kpi", uniqueConstraints = { @UniqueConstraint(name = "uk_plan_employee_kpi", columnNames = {
		"performance_plan_id", "employee_id", "kpi_id" }) })
@Getter
@Setter
@NoArgsConstructor
public class EmployeeKpi {

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Performance plan
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "performance_plan_id", nullable = false)
    private PerformancePlan performancePlan;

    // Employee
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    // KPI selected from KPI master
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "kpi_id", nullable = false)
    private KpiMaster kpi;

    // Target agreed during performance planning
    @Column(name = "target_value", precision = 15, scale = 2)
    private BigDecimal targetValue;

    // KPI weight, e.g. 30%
    @Column(name = "weightage", nullable = false, precision = 5, scale = 2)
    private BigDecimal weightage;

    // Current employee achievement
    @Column(name = "actual_value", precision = 15, scale = 2)
    private BigDecimal actualValue;

    // Progress percentage
    @Column(name = "progress_percentage", precision = 5, scale = 2)
    private BigDecimal progressPercentage;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    // Employee rating during self-assessment
    @Column(name = "self_rating", precision = 5, scale = 2)
    private BigDecimal selfRating;

    // Manager's rating
    @Column(name = "manager_rating", precision = 5, scale = 2)
    private BigDecimal managerRating;

    // Calculated weighted score
    @Column(name = "final_score", precision = 5, scale = 2)
    private BigDecimal finalScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private KpiStatus status = KpiStatus.DRAFT;
    
}
