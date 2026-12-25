package com.pms.system.master.service;

import java.util.List;

import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.ExecutiveGoalSheetSetter;
import com.pms.system.user.entity.User;

public interface ExecutiveGoalSheetSetterService {

	List<ExecutiveGoalSheetSetter> getAll();

	void save(Long setterRoleId, List<String> executiveRoles);

	void delete(Long id);

	boolean canSetFor(User user, Employee employee);

	boolean canSetAny(User user);

	boolean canSetForUsername(String username, Employee employee);
}
