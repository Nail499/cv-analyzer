package com.cvanalyzer.repository;

import com.cvanalyzer.model.CvAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CvAnalysisRepository extends JpaRepository<CvAnalysis,String> {
    List<CvAnalysis> findByUserId(String userId);
    Optional<CvAnalysis> findByIdAndUserId(String id, String userId);
    List<CvAnalysis> findTop100ByOrderByCreatedAtDesc();
}
