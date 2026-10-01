package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.IntegrationLog;

@Repository
public interface IntegrationLogRepository extends JpaRepository<IntegrationLog, Long> {

	Optional<IntegrationLog> findByLogCode(String logCode);

	boolean existsByLogCode(String logCode);

	List<IntegrationLog> findByIntegrationTypeOrderByCreatedAtDesc(String integrationType);

	List<IntegrationLog> findByStatusOrderByCreatedAtDesc(String status);

	List<IntegrationLog> findByEntityTypeOrderByCreatedAtDesc(String entityType);
}
