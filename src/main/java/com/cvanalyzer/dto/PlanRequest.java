package com.cvanalyzer.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

// PlanRequest.java
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class PlanRequest {
    private String cvId;
    private String area;
    private int weekNumber; // Yeni əlavə olunan sahə

    // Getter və Setter-lər
}