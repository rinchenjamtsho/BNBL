package com.pms.system.pms.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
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
@Table(name = "tbl_kpi_progress")
public class KpiProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Employee KPI being updated
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_kpi_id", nullable = false)
    private EmployeeKpi employeeKpi;

    // Date employee is reporting progress
    @Column(name = "progress_date", nullable = false)
    private LocalDate progressDate;

    // Achievement at this point
    @Column(name = "actual_value", precision = 15, scale = 2)
    private BigDecimal actualValue;

    // Progress percentage: 0 - 100
    @Column(name = "progress_percentage", precision = 5, scale = 2)
    private BigDecimal progressPercentage;

    // Employee's progress comments
    @Column(name = "employee_comments", length = 1000)
    private String employeeComments;

    // Evidence/document reference
    @Column(name = "evidence_path", length = 500)
    private String evidencePath;

    // Manager's feedback
    @Column(name = "manager_comments", length = 1000)
    private String managerComments;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();

        if (progressDate == null) {
            progressDate = LocalDate.now();
        }
    }

    @PreUpdate
    public void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
