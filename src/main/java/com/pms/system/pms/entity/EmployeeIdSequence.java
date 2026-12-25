package com.pms.system.pms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tbl_employee_id_sequence")
@Getter
@Setter
@NoArgsConstructor
public class EmployeeIdSequence {

	@Id
	@Column(name = "sequence_name", length = 50)
	private String sequenceName;

	@Column(name = "next_value", nullable = false)
	private Long nextValue;
}
