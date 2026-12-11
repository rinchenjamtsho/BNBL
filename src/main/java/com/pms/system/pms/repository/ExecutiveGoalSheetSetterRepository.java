package com.pms.system.pms.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pms.system.pms.entity.ExecutiveGoalSheetSetter;

public interface ExecutiveGoalSheetSetterRepository extends JpaRepository<ExecutiveGoalSheetSetter, Long> {

	Optional<ExecutiveGoalSheetSetter> findByExecutiveRole(String executiveRole);
}