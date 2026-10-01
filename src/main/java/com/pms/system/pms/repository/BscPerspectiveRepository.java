package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.BscPerspective;

@Repository
public interface BscPerspectiveRepository extends JpaRepository<BscPerspective, Long> {

	Optional<BscPerspective> findByPerspectiveCode(String perspectiveCode);

	boolean existsByPerspectiveCode(String perspectiveCode);

	List<BscPerspective> findByActiveTrueOrderByDisplayOrderAsc();
}
