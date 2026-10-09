package com.pms.system.pms.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pms.system.pms.entity.GoalSheetPermission;

public interface GoalSheetPermissionRepository extends JpaRepository<GoalSheetPermission, Long> {

	Optional<GoalSheetPermission> findByRoleId(Long roleId);
}
