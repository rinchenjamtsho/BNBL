package com.pms.system.employee.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.Employee;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Long> {

	Optional<Employee> findByEmployeeCode(String employeeCode);

	Optional<Employee> findByEmailIgnoreCase(String email);

	boolean existsByEmployeeCode(String employeeCode);

	boolean existsByEmail(String email);

	List<Employee> findByDepartmentId(Long departmentId);

	List<Employee> findByDesignationId(Long designationId);

	List<Employee> findByManagerId(Long managerId);

	long countByManagerId(Long managerId);

	Optional<Employee> findFirstByManagerIsNull();

}
