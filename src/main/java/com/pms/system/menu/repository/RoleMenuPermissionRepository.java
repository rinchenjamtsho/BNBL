package com.pms.system.menu.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.menu.entity.RoleMenuPermission;

@Repository
public interface RoleMenuPermissionRepository extends JpaRepository<RoleMenuPermission, Long> {

	List<RoleMenuPermission> findByRole_RoleId(Long roleId);

	Optional<RoleMenuPermission> findByRole_RoleIdAndMenu_Id(Long roleId, Long menuId);

}
