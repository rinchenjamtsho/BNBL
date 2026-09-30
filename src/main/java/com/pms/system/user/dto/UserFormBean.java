package com.pms.system.user.dto;

import java.time.LocalDateTime;

import com.pms.system.enums.ApplicationStatus;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Getter
@Setter
@NoArgsConstructor
public class UserFormBean {
	
	private Long Id;
	private String firstname;
	private String middlename;
	private String lastname;
	private String cidno;
	private String contactno;
	private String username;
	private String password;
	private String confirmpwd;
	private String emailAddress;
	
	private ApplicationStatus status;
	
	private LocalDateTime createdat;
	private String createdBy;
	
	private LocalDateTime updatedat;

	private String verifier_remarks;
	private String verified_by;
	private LocalDateTime verified_at;

	private String approval_remarks;
	private String approved_by;
	private LocalDateTime approved_at;
	
	private Integer failedLoginAttempts = 0;

	private LocalDateTime loginLockedUntil;

	private LocalDateTime lastFailedLogin;
	
	
}
