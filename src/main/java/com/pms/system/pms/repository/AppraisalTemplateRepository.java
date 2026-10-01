package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.AppraisalTemplate;

@Repository
public interface AppraisalTemplateRepository extends JpaRepository<AppraisalTemplate, Long> {

	Optional<AppraisalTemplate> findByTemplateCode(String templateCode);

	boolean existsByTemplateCode(String templateCode);

	List<AppraisalTemplate> findByActiveTrueOrderByTemplateNameAsc();

	List<AppraisalTemplate> findByEmployeeGroupIdOrderByTemplateNameAsc(Long employeeGroupId);
}
