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
@Table(name = "tbl_bsc_perspective")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BscPerspective {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "perspective_code", nullable = false, unique = true, length = 30)
    private String perspectiveCode;

    @Column(name = "perspective_name", nullable = false, length = 150)
    private String perspectiveName;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "display_order")
    private Integer displayOrder;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;
}