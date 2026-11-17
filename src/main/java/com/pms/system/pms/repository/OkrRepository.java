package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.Okr;

@Repository
public interface OkrRepository extends JpaRepository<Okr, Long> {

	Optional<Okr> findByOkrCode(String okrCode);

	boolean existsByOkrCode(String okrCode);

	List<Okr> findByActiveTrueOrderByObjectiveAsc();

	List<Okr> findByActiveTrueAndPerformanceCycleIdOrderByObjectiveAsc(Long performanceCycleId);

	List<Okr> findByStrategicObjectiveIdOrderByObjectiveAsc(Long strategicObjectiveId);

	List<Okr> findByDepartmentCodeOrderByObjectiveAsc(String departmentCode);

	boolean existsByStrategicObjectiveId(Long strategicObjectiveId);
}
