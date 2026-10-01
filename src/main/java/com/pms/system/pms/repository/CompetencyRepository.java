package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.Competency;

@Repository
public interface CompetencyRepository extends JpaRepository<Competency, Long> {

	Optional<Competency> findByCompetencyCode(String competencyCode);

	List<Competency> findByActiveTrueOrderByCompetencyNameAsc();

	List<Competency> findByCompetencyTypeOrderByCompetencyNameAsc(String competencyType);
}
