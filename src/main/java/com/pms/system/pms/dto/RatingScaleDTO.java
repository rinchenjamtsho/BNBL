package com.pms.system.pms.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RatingScaleDTO {

	private Long id;

	private String ratingCode;

	private String ratingName;

	private Double ratingValue;

	private Double minimumScore;

	private Double maximumScore;

	private String description;

	private Integer displayOrder;

	private Boolean active;
}
