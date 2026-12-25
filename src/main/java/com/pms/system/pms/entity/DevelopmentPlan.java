package com.pms.system.pms.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.pms.system.enums.DevelopmentStatus;
import com.pms.system.enums.DevelopmentType;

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
@Table(name = "tbl_development_plan")
public class DevelopmentPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Employee's performance plan
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "performance_plan_id", nullable = false)
    private PerformancePlan performancePlan;

    // Type of development activity
    @Enumerated(EnumType.STRING)
    @Column(name = "development_type", nullable = false, length = 30)
    private DevelopmentType developmentType;

    @Column(name = "development_title", nullable = false, length = 150)
    private String developmentTitle;

    @Column(name = "description", length = 1000)
    private String description;

    // Expected result from this development activity
    @Column(name = "expected_outcome", length = 500)
    private String expectedOutcome;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "target_date")
    private LocalDate targetDate;

    @Column(name = "completion_date")
    private LocalDate completionDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private DevelopmentStatus status = DevelopmentStatus.PLANNED;

    @Column(name = "employee_comments", length = 500)
    private String employeeComments;

    @Column(name = "manager_comments", length = 500)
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
    protected void onCreate() {
        createdAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
    }
}
