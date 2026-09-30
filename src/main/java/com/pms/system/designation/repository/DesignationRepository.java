package com.pms.system.designation.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.Designation;

@Repository
public interface DesignationRepository extends JpaRepository<Designation, Long> {

	boolean existsByDesignationCode(String designationCode);

	boolean existsByDesignationName(String designationName);

	boolean existsByDesignationCodeAndIdNot(String designationCode, Long id);

	boolean existsByDesignationNameAndIdNot(String designationName, Long id);

	List<Designation> findByActiveTrueOrderByDesignationNameAsc();

}
