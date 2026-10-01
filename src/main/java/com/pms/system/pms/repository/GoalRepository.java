package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.Goal;

@Repository
public interface GoalRepository extends JpaRepository<Goal, Long> {

	Optional<Goal> findByGoalCode(String goalCode);

	boolean existsByGoalCode(String goalCode);

	List<Goal> findByActiveTrueOrderByGoalTitleAsc();

	List<Goal> findByGoalSheetIdOrderByGoalTitleAsc(Long goalSheetId);

	List<Goal> findByStrategicObjectiveIdOrderByGoalTitleAsc(Long strategicObjectiveId);

	List<Goal> findByOkrIdOrderByGoalTitleAsc(Long okrId);

	List<Goal> findByBscPerspectiveIdOrderByGoalTitleAsc(Long bscPerspectiveId);
}
