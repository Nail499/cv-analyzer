package com.cvanalyzer.model;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;

@Entity
@Data
@Table(name = "cv_analyses")
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Builder
public class CvAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    String originalFileName;

    @Column(columnDefinition = "TEXT")
    String extractedText;

    @Column(columnDefinition = "TEXT")
    String strengths;

    @Column(columnDefinition = "TEXT")
    String improvements;

    @Column(columnDefinition = "TEXT")
    String skills;

    @Column(columnDefinition = "TEXT")
    String professionalSummary;

    String atsScore;

    String jobMatchScore;

    @Column(columnDefinition = "TEXT")
    String recommendations;

    @Enumerated(EnumType.STRING)
    AnalysisStatus status;

    LocalDateTime createdAt;

    @ManyToOne
    @JoinColumn(name="user_id")
    User user;

    @PrePersist
    public void prePersist() {
        createdAt = LocalDateTime.now();
        status = AnalysisStatus.PENDING;
    }
}
