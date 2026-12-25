package com.pms.system.systemconfig;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.pms.system.enums.PerformanceGroup;
import com.pms.system.master.repository.EmployeeGroupRepository;
import com.pms.system.pms.entity.EmployeeGroup;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class PerformanceGroupInitializer implements CommandLineRunner {

	private final EmployeeGroupRepository employeeGroupRepository;

	@Override
	public void run(String... args) {
		var groups = employeeGroupRepository.findAll();
		for (PerformanceGroup category : PerformanceGroup.values()) {
			EmployeeGroup existing = groups.stream()
					.filter(group -> PerformanceGroup.from(group).orElse(null) == category)
					.findFirst().orElse(null);
			if (existing == null) {
				EmployeeGroup group = new EmployeeGroup();
				group.setGroupCode(category.getCode());
				group.setGroupName(category.getName());
				group.setDescription("Employee performance category " + category.getName());
				group.setActive(true);
				groups.add(employeeGroupRepository.save(group));
			} else if (!Boolean.TRUE.equals(existing.getActive())) {
				existing.setActive(true);
				employeeGroupRepository.save(existing);
			}
		}
	}
}
