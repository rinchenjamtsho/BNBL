package com.pms.system.master.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.DesignationGrouping;

@Repository
public interface DesignationGroupingRepository extends JpaRepository<DesignationGrouping, Long> {

	List<DesignationGrouping> findAllByOrderByDesignationDesignationNameAsc();

	Optional<DesignationGrouping> findByDesignationId(Long designationId);

	Optional<DesignationGrouping> findByDesignationIdAndActiveTrue(Long designationId);
}
