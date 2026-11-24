package com.pms.system.pms.dto;

import java.time.LocalDateTime;

public record RatingConvergenceHistoryDTO(
		Double previousRating,
		Double newRating,
		String actorUsername,
		String actorDesignation,
		String remarks,
		LocalDateTime createdAt) {
}
