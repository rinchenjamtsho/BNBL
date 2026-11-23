package com.pms.system.employee.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.Employee;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Long> {

	interface DepartmentLookup {
		String getDepartmentCode();
		String getDepartmentName();
	}

	interface DesignationLookup {
		String getDesignationCode();
		String getDesignationName();
	}

	Optional<Employee> findByEmployeeCode(String employeeCode);

	Optional<Employee> findByEmployeeCodeIgnoreCase(String employeeCode);

	Optional<Employee> findByEmailIgnoreCase(String email);

	List<Employee> findAllByEmailIgnoreCase(String email);

	@Query("select employee.positionJobTitle from Employee employee where employee.id = :employeeId")
	Optional<String> findDesignationNameByEmployeeId(@Param("employeeId") Long employeeId);

	boolean existsByEmployeeCode(String employeeCode);

	boolean existsByEmail(String email);

	List<Employee> findByDepartmentCodeIgnoreCase(String departmentCode);

	List<Employee> findByDesignationCodeIgnoreCase(String designationCode);

	List<Employee> findByEmployeeGroup_Id(Long employeeGroupId);

	List<Employee> findByManagerId(Long managerId);

	long countByManagerId(Long managerId);

	Optional<Employee> findFirstByManagerIsNull();

	@Query("select distinct employee.departmentCode as departmentCode, employee.department as departmentName "
			+ "from Employee employee where employee.departmentCode is not null "
			+ "and employee.departmentCode <> '' order by employee.department")
	List<DepartmentLookup> findDistinctDepartments();

	@Query("select distinct employee.designationCode as designationCode, "
			+ "employee.positionJobTitle as designationName from Employee employee "
			+ "where employee.designationCode is not null and employee.designationCode <> '' "
			+ "order by employee.positionJobTitle")
	List<DesignationLookup> findDistinctDesignations();

}
