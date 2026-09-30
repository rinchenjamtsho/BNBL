package com.pms.system.user.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.user.entity.User;
import com.pms.system.user.entity.UserRoles;


public interface UserRoleRepository extends JpaRepository<UserRoles, Long> {

	List<UserRoles> findByUserId(Long Id);

	void deleteByUserId(Long Id);

	// Optional: check if mapping exists
	boolean existsByUserIdAndRole_RoleId(Long userId, Long roleId);

	List<UserRoles> findByUser_Id(Long userId);

	@Modifying
	@Transactional
	void deleteByUser_Id(Long userId);

	@Query("SELECT ur.role.id FROM UserRoles ur WHERE ur.user.id = :userId")
	List<Long> findRoleIdsByUserId(@Param("userId") Long userId);

	// Find all users with a specific role
	@Query("SELECT DISTINCT ur.user FROM UserRoles ur WHERE ur.role.roleName = :roleName")
	List<User> findUsersByRoleName(@Param("roleName") String roleName);

	@Modifying
	@Transactional
	@Query("""
			DELETE FROM UserRoles ur
			WHERE ur.user.id = :userId
			AND ur.role.roleId NOT IN :roleIds
			""")
	void deleteRemovedRoles(@Param("userId") Long userId, @Param("roleIds") List<Long> roleIds);
}
