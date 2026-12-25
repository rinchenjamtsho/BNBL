package com.pms.system.pms.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tbl_employee_lifecycle_history")
@Getter
@Setter
@NoArgsConstructor
public class EmployeeLifecycleHistory {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "employee_id", nullable = false)
	private Long employeeId;

	@Column(name = "source_event_id", nullable = false, unique = true, length = 150)
	private String sourceEventId;

	@Column(name = "event_type", nullable = false, length = 60)
	private String eventType;

	@Column(name = "source_changed_at", nullable = false)
	private LocalDateTime sourceChangedAt;

	@Column(name = "previous_department", length = 450)
	private String previousDepartment;

	@Column(name = "new_department", length = 450)
	private String newDepartment;

	@Column(name = "previous_vertical", length = 450)
	private String previousVertical;

	@Column(name = "new_vertical", length = 450)
	private String newVertical;

	@Column(name = "previous_branch", length = 450)
	private String previousBranch;

	@Column(name = "new_branch", length = 450)
	private String newBranch;

	@Column(name = "previous_designation", length = 450)
	private String previousDesignation;

	@Column(name = "new_designation", length = 450)
	private String newDesignation;

	@Column(name = "previous_position", length = 450)
	private String previousPosition;

	@Column(name = "new_position", length = 450)
	private String newPosition;

	@Column(name = "previous_role_band", length = 150)
	private String previousRoleBand;

	@Column(name = "new_role_band", length = 150)
	private String newRoleBand;

	@Column(name = "previous_employment_status", length = 90)
	private String previousEmploymentStatus;

	@Column(name = "new_employment_status", length = 90)
	private String newEmploymentStatus;

	@Column(name = "previous_manager_id")
	private Long previousManagerId;

	@Column(name = "new_manager_id")
	private Long newManagerId;

	@Column(name = "previous_date_of_joining")
	private LocalDate previousDateOfJoining;

	@Column(name = "new_date_of_joining")
	private LocalDate newDateOfJoining;
}
