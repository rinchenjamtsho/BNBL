package com.pms.system.pms.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.pms.system.enums.EmploymentStatus;

import jakarta.persistence.Column;
import jakarta.persistence.ConstraintMode;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Immutable
@Table(name = "tbl_employee")
public class Employee {

	@Id
	@Column(name = "id")
	private Long id;

	@Column(name = "company_code", length = 150)
	private String companyCode;

	@Column(name = "company_name", length = 450)
	private String companyName;

	@Column(name = "employee_code", length = 150)
	private String employeeCode;

	@Column(name = "employee_name", length = 450)
	private String employeeName;

	@Column(name = "gender", length = 60)
	private String gender;

	@Column(name = "designation_code", length = 150)
	private String designationCode;

	@Column(name = "position_job_title", length = 450)
	private String positionJobTitle;

	@Column(name = "report_to_position_code", length = 150)
	private String reportToPositionCode;

	@Column(name = "report_to_position", length = 450)
	private String reportToPosition;

	@Column(name = "role_band", length = 150)
	private String roleBand;

	@Column(name = "role_level", length = 150)
	private String roleLevel;

	@Column(name = "employee_type_code", length = 150)
	private String employeeTypeCode;

	@Column(name = "employment_type", length = 300)
	private String employmentType;

	@Column(name = "employee_status", length = 90)
	private String employeeStatus;

	@Column(name = "department_code", length = 150)
	private String departmentCode;

	@Column(name = "department", length = 450)
	private String department;

	@Column(name = "vertical_code", length = 150)
	private String verticalCode;

	@Column(name = "vertical", length = 450)
	private String vertical;

	@Column(name = "branch_code", length = 150)
	private String branchCode;

	@Column(name = "branch", length = 450)
	private String branch;

	@Column(name = "extension_code", length = 150)
	private String extensionCode;

	@Column(name = "extension", length = 450)
	private String extension;

	@Column(name = "email", length = 450)
	private String email;

	@Column(name = "cid_number", length = 60)
	private String cidNumber;

	@Column(name = "erpnext_modified_at")
	private LocalDateTime erpnextModifiedAt;

	@Column(name = "last_synced_at")
	private LocalDateTime lastSyncedAt;

	@Column(name = "created_at")
	private LocalDateTime createdAt;

	@Column(name = "updated_at")
	private LocalDateTime updatedAt;

	@Column(name = "created_by", length = 300)
	private String createdBy;

	@Column(name = "date_of_joining")
	private LocalDate dateOfJoining;

	@Column(name = "employment_status", length = 30, columnDefinition = "char(30)")
	private String employmentStatusValue;

	@Column(name = "mobile_number", length = 60)
	private String mobileNumber;

	@Column(name = "updated_by", length = 300)
	private String updatedBy;

	@Column(name = "department_id")
	private Long departmentId;

	@Column(name = "designation_id")
	private Long designationId;

	@Column(name = "employee_group_id")
	private Long employeeGroupId;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "employee_group_id", insertable = false, updatable = false,
			foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
	private EmployeeGroup employeeGroup;

	@Column(name = "manager_id")
	private Long managerId;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "manager_id", insertable = false, updatable = false,
			foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
	private Employee manager;

	@OneToMany(mappedBy = "manager", fetch = FetchType.LAZY)
	private List<Employee> subordinates = new ArrayList<>();

	public EmploymentStatus getEmploymentStatus() {
		if (employmentStatusValue != null && !employmentStatusValue.isBlank()) {
			return EmploymentStatus.valueOf(employmentStatusValue.trim().toUpperCase(Locale.ROOT));
		}
		if (employeeStatus == null || employeeStatus.isBlank()) {
			return null;
		}
		String status = employeeStatus.trim().toLowerCase(Locale.ROOT);
		if (status.equals("in service") || status.equals("active")) {
			return EmploymentStatus.ACTIVE;
		}
		if (status.equals("not in service") || status.equals("inactive")) {
			return EmploymentStatus.INACTIVE;
		}
		if (status.contains("resign")) {
			return EmploymentStatus.RESIGNED;
		}
		if (status.contains("terminat")) {
			return EmploymentStatus.TERMINATED;
		}
		if (status.contains("retir")) {
			return EmploymentStatus.RETIRED;
		}
		throw new IllegalStateException("Unsupported employee status: " + employeeStatus);
	}

	public void setEmploymentStatus(EmploymentStatus employmentStatus) {
		this.employmentStatusValue = employmentStatus == null ? null : employmentStatus.name();
	}
}
