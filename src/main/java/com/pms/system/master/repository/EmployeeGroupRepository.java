package com.pms.system.master.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.EmployeeGroup;

@Repository
public interface EmployeeGroupRepository extends JpaRepository<EmployeeGroup, Long> {

}
