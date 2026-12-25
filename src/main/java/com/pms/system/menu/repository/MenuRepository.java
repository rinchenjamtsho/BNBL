package com.pms.system.menu.repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.pms.system.menu.entity.Menu;


@Repository
public interface MenuRepository extends JpaRepository<Menu, Long> {

	@Query("""
			    SELECT DISTINCT m
			    FROM UserRoles ur
			    JOIN ur.role r
			    JOIN r.menus m
			    LEFT JOIN FETCH m.parent
			    WHERE ur.user.id = :userId
			    ORDER BY m.displayOrder ASC
			""")
	List<Menu> findMenusByUserId(@Param("userId") Long userId);
	
	@Query("""
		    SELECT DISTINCT m
		    FROM UserRoles ur
		    JOIN ur.role r
		    JOIN r.menus m
		    LEFT JOIN FETCH m.parent
		    WHERE ur.user.id = :userId
		""")
List<Menu> getSidebarMenus(@Param("userId") Long userId);
	

	List<Menu> findByParentId(Long parentId);


	@Query("SELECT m FROM Menu m LEFT JOIN FETCH m.parent ORDER BY m.displayOrder ASC")
	List<Menu> findAllWithParents();

	List<Menu> findAllByMenuUrl(String menuUrl);

	Optional<Menu> findFirstByMenuNameIgnoreCase(String menuName);


}