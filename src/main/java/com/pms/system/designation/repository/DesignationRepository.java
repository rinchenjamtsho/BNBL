package com.pms.system.designation.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.Designation;

@Repository
public interface DesignationRepository  extends JpaRepository<Designation, Long>{

}
