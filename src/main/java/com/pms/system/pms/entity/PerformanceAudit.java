package com.pms.system.pms.entity;

import java.time.LocalDateTime;

import com.pms.system.enums.AuditActionType;
import com.pms.system.enums.AuditEntityType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tbl_performance_audit")
public class PerformanceAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Type of record affected
    // Example: PERFORMANCE_PLAN, KPI, REVIEW, RATING
    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 50)
    private AuditEntityType entityType;

    // ID of the affected record
    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    // Action performed
    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 30)
    private AuditActionType actionType;

    // Previous value/status
    @Column(name = "old_value", columnDefinition = "TEXT")
    private String oldValue;

    // New value/status
    @Column(name = "new_value", columnDefinition = "TEXT")
    private String newValue;

    // Optional explanation
    @Column(name = "remarks", length = 1000)
    private String remarks;

    // User who performed the action
    @Column(name = "performed_by", nullable = false, length = 100)
    private String performedBy;

    @Column(name = "performed_at", nullable = false)
    private LocalDateTime performedAt;

    @PrePersist
    protected void onCreate() {

        if (performedAt == null) {
            performedAt = LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE);
        }
    }

}
