package com.pms.system.department.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.Department;


@Repository
public interface DepartmentRepository extends JpaRepository<Department, Long> {

    Optional<Department> findByDepartmentCode(
            String departmentCode);

    boolean existsByDepartmentCode(
            String departmentCode);

    boolean existsByDepartmentName(
            String departmentName);

    List<Department> findByActiveTrueOrderByDepartmentNameAsc();
}
