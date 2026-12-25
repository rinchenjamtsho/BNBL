package com.pms.system.user.entity;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

import com.pms.system.enums.ApplicationStatus;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "tbl_users")
public class User implements Serializable {

	// listing the user entity
	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name="USER_ID")
	private Long Id;

	@Column(name = "USER_FIRST_NAME")
	private String firstname;
	@Column(name = "USER_MIDDLE_NAME")
	private String middlename;
	@Column(name = "USER_LAST_NAME")
	private String lastname;
	@Column(name = "USER_CID_NO")
	private String cidno;
	@Column(name = "USER_CONTACT_NO")
	private String contactno;
	@Column(name = "USER_LOGIN_ID")
	private String username;
	@Column(name = "USER_LOGIN_PWD")
	private String password;
	
	@Column(name = "CREATED_AT")
	private LocalDateTime createdat;
	
	@Column(name = "created_by")
	private String createdBy;
	
	@Column(name = "UPDATED_AT")
	private LocalDateTime updateat;
	
	@Enumerated(EnumType.STRING)
	private ApplicationStatus status;
	
	@Column(name = "email_address")
	private String emailAddress;
	
	private String verifier_remarks;
	private String verified_by;
	private LocalDateTime verified_at;

	private String approval_remarks;
	private String approved_by;
	private LocalDateTime approved_at;
	
	@Column(name = "failed_login_attempts")
	private Integer failedLoginAttempts = 0;

	@Column(name = "login_locked_until")
	private LocalDateTime loginLockedUntil;

	@Column(name = "last_failed_login")
	private LocalDateTime lastFailedLogin;
	

	// 🔥 User → UserRoles (One-to-Many)
	@OneToMany(mappedBy = "user", fetch = FetchType.EAGER, cascade = CascadeType.ALL, orphanRemoval = true)
	private Set<UserRoles> userRoles = new HashSet<>();

	// Constructors
	public User() {
	}

	// Helper methods (VERY IMPORTANT)
	public void addRole(Role role) {
		UserRoles userRole = new UserRoles();
		userRole.setUser(this);
		userRole.setRole(role);
		userRoles.add(userRole);
	}

	public void removeRole(Role role) {
		userRoles.removeIf(ur -> ur.getRole().equals(role));
	}

}
