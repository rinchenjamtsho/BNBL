package com.pms.system.pms.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class DepartmentDTO {

    private Long id;

    private String departmentCode;

    private String departmentName;

    private String description;

    private Boolean active;

}
