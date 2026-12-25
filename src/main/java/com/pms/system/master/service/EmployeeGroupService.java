package com.pms.system.master.service;

import java.util.List;

import com.pms.system.pms.dto.EmployeeGroupDTO;

public interface EmployeeGroupService {

	List<EmployeeGroupDTO> getAllEmployeeGroup();

	List<EmployeeGroupDTO> getPerformanceGroups();
}
