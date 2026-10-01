package com.pms.system.pms.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.pms.system.pms.entity.RatingScale;

@Repository
public interface RatingScaleRepository extends JpaRepository<RatingScale, Long> {

	Optional<RatingScale> findByRatingCode(String ratingCode);

	boolean existsByRatingCode(String ratingCode);

	List<RatingScale> findByActiveTrueOrderByDisplayOrderAsc();
}
