package com.pms.system.pms.dto;

import java.time.LocalDateTime;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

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
public class EmployeeGroupDTO {

    private Long id;

    @NotBlank(message = "Employee group code is required")
    @Size(max = 20, message = "Employee group code cannot exceed 20 characters")
    private String groupCode;

    @NotBlank(message = "Employee group name is required")
    @Size(max = 100, message = "Employee group name cannot exceed 100 characters")
    private String groupName;

    @Size(max = 500, message = "Description cannot exceed 500 characters")
    private String description;

    @Builder.Default
    private Boolean active = true;

    private LocalDateTime createdAt;

}