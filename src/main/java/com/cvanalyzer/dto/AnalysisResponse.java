package com.cvanalyzer.dto;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AnalysisResponse {
    String id;
    String originalFileName;
    String strengths;
    String improvements;
    String skills;
    String professionalSummary;
    String atsScore;
    String jobMatchScore;
    String recommendations;
    String status;
    LocalDateTime createdAt;
}
