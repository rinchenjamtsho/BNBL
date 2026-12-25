package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.StrategicObjective;

@Repository
public interface StrategicObjectiveRepository extends JpaRepository<StrategicObjective, Long> {

	Optional<StrategicObjective> findByObjectiveCode(String objectiveCode);

	boolean existsByObjectiveCode(String objectiveCode);

	List<StrategicObjective> findByActiveTrueOrderByObjectiveNameAsc();

	List<StrategicObjective> findByActiveTrueAndPerformanceCycleIdOrderByObjectiveNameAsc(Long performanceCycleId);

	List<StrategicObjective> findByBscPerspectiveIdOrderByObjectiveNameAsc(Long bscPerspectiveId);

	List<StrategicObjective> findByParentObjectiveIdOrderByObjectiveNameAsc(Long parentObjectiveId);

	boolean existsByParentObjectiveId(Long parentObjectiveId);

	List<StrategicObjective> findByObjectiveLevelAndTargetYearOrderByObjectiveNameAsc(String objectiveLevel, Integer targetYear);

	@Query("SELECT so FROM StrategicObjective so WHERE so.active = true AND so.parentObjectiveId IS NULL ORDER BY so.objectiveName")
	List<StrategicObjective> findRootObjectives();
}
