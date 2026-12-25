package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.enums.AuditEntityType;
import com.pms.system.pms.entity.AuditLog;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

	Optional<AuditLog> findByLogCode(String logCode);

	boolean existsByLogCode(String logCode);

	List<AuditLog> findByUserIdOrderByCreatedAtDesc(Long userId);

	List<AuditLog> findByUsernameOrderByCreatedAtDesc(String username);

	List<AuditLog> findByEntityTypeOrderByCreatedAtDesc(AuditEntityType entityType);

	List<AuditLog> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(AuditEntityType entityType, Long entityId);
}
