package com.pms.system.pms.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.pms.system.pms.dto.EmployeeDTO;
import com.pms.system.pms.entity.Employee;

@Mapper(componentModel = "spring")
public interface EmployeeMapper {

	@Mapping(source = "department.id", target = "departmentId")
	@Mapping(source = "department.departmentName", target = "departmentName")

	@Mapping(source = "designation.id", target = "designationId")
	@Mapping(source = "designation.designationName", target = "designationName")

	@Mapping(source = "employeeGroup.id", target = "employeeGroupId")
	@Mapping(source = "employeeGroup.groupName", target = "employeeGroupName")

	@Mapping(source = "manager.id", target = "managerId")
	@Mapping(source = "manager.employeeName", target = "managerName")
	
	@Mapping(source = "dateOfJoining", target = "dateOfJoining")
	EmployeeDTO toDto(Employee employee);

	@Mapping(target = "department", ignore = true)
	@Mapping(target = "designation", ignore = true)
	@Mapping(target = "employeeGroup", ignore = true)
	@Mapping(target = "manager", ignore = true)
	Employee toEntity(EmployeeDTO dto);
}
