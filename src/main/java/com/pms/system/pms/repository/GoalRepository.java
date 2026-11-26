package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.pms.system.pms.entity.Goal;

@Repository
public interface GoalRepository extends JpaRepository<Goal, Long> {

	Optional<Goal> findByGoalCode(String goalCode);

	@Query(value = "select * from tbl_goal where id = :goalId for update", nativeQuery = true)
	Optional<Goal> findByIdForRatingUpdate(@Param("goalId") Long goalId);

	boolean existsByGoalCode(String goalCode);

	List<Goal> findByGoalCodeStartingWith(String prefix);

	List<Goal> findByActiveTrueOrderByGoalTitleAsc();

	List<Goal> findByGoalSheetIdOrderByGoalTitleAsc(Long goalSheetId);

	List<Goal> findByGoalSheetIdIn(Collection<Long> goalSheetIds);

	List<Goal> findByAssignedEmployeeId(Long assignedEmployeeId);

	@Query("select goal from Goal goal where goal.goalSheetId = :goalSheetId order by goal.createdAt asc, goal.id asc")
	List<Goal> findAllForGoalSheet(@Param("goalSheetId") Long goalSheetId);

	List<Goal> findByStrategicObjectiveIdOrderByGoalTitleAsc(Long strategicObjectiveId);

	List<Goal> findByOkrIdOrderByGoalTitleAsc(Long okrId);

	List<Goal> findByBscPerspectiveIdOrderByGoalTitleAsc(Long bscPerspectiveId);

	boolean existsByStrategicObjectiveId(Long strategicObjectiveId);

	boolean existsByOkrId(Long okrId);

	boolean existsByRatingScaleId(Long ratingScaleId);

	boolean existsBySelfRatingScaleId(Long selfRatingScaleId);
}
