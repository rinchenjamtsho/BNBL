package com.pms.system.pms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tbl_rating_scale")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RatingScale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rating_code", nullable = false, unique = true, length = 30)
    private String ratingCode;

    @Column(name = "rating_name", nullable = false, length = 100)
    private String ratingName;

    @Column(name = "rating_value", nullable = false)
    private Double ratingValue;

    @Column(name = "minimum_score")
    private Double minimumScore;

    @Column(name = "maximum_score")
    private Double maximumScore;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "display_order")
    private Integer displayOrder;

    @Column(name = "active", nullable = false)
    private Boolean active = true;
}