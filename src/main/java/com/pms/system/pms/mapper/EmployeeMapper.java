package com.pms.system.pms.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.pms.system.pms.dto.EmployeeDTO;
import com.pms.system.pms.entity.Employee;

@Mapper(componentModel = "spring")
public interface EmployeeMapper {

	@Mapping(source = "department", target = "departmentName")
	@Mapping(source = "positionJobTitle", target = "designationName")

	@Mapping(source = "employeeGroupId", target = "employeeGroupId")
	@Mapping(source = "employeeGroup.groupName", target = "employeeGroupName")

	@Mapping(source = "managerId", target = "managerId")
	@Mapping(source = "manager.employeeName", target = "managerName")
	
	@Mapping(source = "dateOfJoining", target = "dateOfJoining")
	EmployeeDTO toDto(Employee employee);

	@Mapping(target = "employeeGroup", ignore = true)
	@Mapping(target = "manager", ignore = true)
	@Mapping(target = "subordinates", ignore = true)
	@Mapping(target = "employmentStatusValue", ignore = true)
	@Mapping(target = "cidNumber", ignore = true)
	Employee toEntity(EmployeeDTO dto);
}
