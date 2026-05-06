package com.cvanalyzer.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class JobMatchRequest {
    @NotBlank
    String analysisId;

    @NotBlank
    String jobDescription;
}
