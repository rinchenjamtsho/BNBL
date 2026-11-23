package com.pms.system.employee;

import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.entity.Employee;

public final class EmployeeIdentityResolver {

	private static final Logger log = LoggerFactory.getLogger(EmployeeIdentityResolver.class);

	private EmployeeIdentityResolver() {
	}

	public static Optional<Employee> resolve(EmployeeRepository employeeRepository, String username, String email) {
		List<Employee> emailMatches = email == null || email.isBlank()
				? List.of() : employeeRepository.findAllByEmailIgnoreCase(email.trim());
		if (emailMatches.size() == 1) {
			return Optional.of(emailMatches.get(0));
		}
		if (username != null && !username.isBlank()) {
			Employee employee = employeeRepository.findByEmployeeCodeIgnoreCase(username.trim()).orElse(null);
			if (employee != null) {
				if (emailMatches.size() > 1) {
					log.warn("Account email for username '{}' matches {} employee records; resolved by employee code.",
							username, emailMatches.size());
				}
				return Optional.of(employee);
			}
		}
		if (emailMatches.size() > 1) {
			log.warn("Cannot uniquely resolve employee for username '{}': account email matches {} employee records.",
					username, emailMatches.size());
		}
		return Optional.empty();
	}
}
