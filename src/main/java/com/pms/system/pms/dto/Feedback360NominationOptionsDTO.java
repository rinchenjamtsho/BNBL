package com.pms.system.pms.dto;

import java.util.List;

import com.pms.system.pms.entity.Employee;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class Feedback360NominationOptionsDTO {

	private boolean subordinateOnly;
	private List<Employee> peers = List.of();
	private List<Employee> subordinates = List.of();
	private List<Employee> supervisors = List.of();
}
