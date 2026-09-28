package com.pms.system.pms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tbl_department")
public class Department {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "department_code", nullable = false, unique = true, length = 20)
	private String departmentCode;

	@Column(name = "department_name", nullable = false, unique = true, length = 100)
	private String departmentName;

	@Column(name = "description", length = 255)
	private String description;

	@Column(name = "active", nullable = false)
	private Boolean active = true;
}
