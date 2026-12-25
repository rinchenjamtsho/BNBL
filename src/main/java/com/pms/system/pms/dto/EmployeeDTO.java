package com.pms.system.pms.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.format.annotation.DateTimeFormat;

import com.pms.system.enums.EmploymentStatus;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class EmployeeDTO {

    private Long id;

    private String employeeCode;

    private String employeeName;

    private String companyCode;

    private String companyName;

    private String gender;

    private String designationCode;

    private String positionJobTitle;

    private String reportToPositionCode;

    private String reportToPosition;

    private String roleBand;

    private String roleLevel;

    private String employeeTypeCode;

    private String employmentType;

    private String employeeStatus;

    private String departmentCode;

    private String department;

    private String verticalCode;

    private String vertical;

    private String branchCode;

    private String branch;

    private String extensionCode;

    private String extension;

    private LocalDateTime erpnextModifiedAt;

    private LocalDateTime lastSyncedAt;

    @NotBlank(message = "Email address is required")
    @Email(message = "Please enter a valid email address")
    @Size(max = 450, message = "Email address cannot exceed 450 characters")
    private String email;

    @Pattern(
    	    regexp = "^[0-9]{8}$",
    	    message = "Mobile number must contain exactly 8 digits"
    	)
    private String mobileNumber;

    private Long designationId;

    private String designationName;
   

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateOfJoining;
    
    private Long employeeGroupId;
    
    private String employeeGroupName;
    
    private Long managerId;
    
    private String managerName;

    private EmploymentStatus employmentStatus;

    // Department
    private Long departmentId;

    private String departmentName;

    // Audit information
    private LocalDateTime createdAt;

    private String createdBy;

    private LocalDateTime updatedAt;

    private String updatedBy;

}
