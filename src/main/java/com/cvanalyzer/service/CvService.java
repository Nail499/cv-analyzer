package com.cvanalyzer.service;

import com.cvanalyzer.dto.AnalysisResponse;
import com.cvanalyzer.dto.JobMatchRequest;
import com.cvanalyzer.model.AnalysisStatus;
import com.cvanalyzer.model.CvAnalysis;
import com.cvanalyzer.model.User;
import com.cvanalyzer.repository.CvAnalysisRepository;
import com.cvanalyzer.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CvService {

    private final CvAnalysisRepository cvAnalysisRepository;
    private final UserRepository userRepository;
    private final PdfService pdfService;
    private final AiService aiService;

    public AnalysisResponse uploadAndAnalyze(MultipartFile file) throws Exception {
        User user = getCurrentUser();

        String extractedText = pdfService.extractText(file);

        CvAnalysis analysis = CvAnalysis.builder()
                .originalFileName(file.getOriginalFilename())
                .extractedText(extractedText)
                .status(AnalysisStatus.PROCESSING)
                .user(user)
                .build();

        // PROCESSING statusunu DB-yə yazırıq ki, prePersist-in PENDING-i üstünü örtməsin
        analysis.setStatus(AnalysisStatus.PROCESSING);
        cvAnalysisRepository.save(analysis);

        aiService.analyzeCv(extractedText)
                .thenAccept(result -> {
                    // FIX: parse xətası artıq exception atdığı üçün buraya yalnız uğurlu nəticə gəlir
                    analysis.setStrengths((String) result.getOrDefault("strengths", ""));
                    analysis.setImprovements((String) result.getOrDefault("improvements", ""));
                    analysis.setProfessionalSummary((String) result.getOrDefault("professionalSummary", ""));
                    analysis.setAtsScore((String) result.getOrDefault("atsScore", ""));
                    analysis.setRecommendations((String) result.getOrDefault("recommendations", ""));
                    analysis.setSkills(result.getOrDefault("skills", List.of()).toString());
                    analysis.setStatus(AnalysisStatus.DONE);
                    cvAnalysisRepository.save(analysis);
                    log.info("CV analizi tamamlandı: id={}", analysis.getId());
                })
                .exceptionally(ex -> {
                    // FIX: failedFuture istifadə edildiyindən bu blok artıq işləyir
                    log.error("CV analizi uğursuz oldu: id={}, xəta={}", analysis.getId(), ex.getMessage());
                    analysis.setStatus(AnalysisStatus.FAILED);
                    analysis.setRecommendations("Analiz zamanı xəta baş verdi: " + ex.getMessage());
                    cvAnalysisRepository.save(analysis);
                    return null;
                });

        return toResponse(analysis);
    }

    public AnalysisResponse getAnalysis(String id) {
        User user = getCurrentUser();
        CvAnalysis analysis = cvAnalysisRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new NoSuchElementException("Analiz tapılmadı"));
        return toResponse(analysis);
    }

    public List<AnalysisResponse> getMyAnalyses() {
        User user = getCurrentUser();
        return cvAnalysisRepository.findByUserId(user.getId())
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public AnalysisResponse analyzeJobMatch(JobMatchRequest request) throws Exception {
        User user = getCurrentUser();
        CvAnalysis analysis = cvAnalysisRepository.findByIdAndUserId(request.getAnalysisId(), user.getId())
                .orElseThrow(() -> new NoSuchElementException("Analiz tapılmadı"));

        // Status-u yenidən PROCESSING et ki, frontend polling edə bilsin
        analysis.setStatus(AnalysisStatus.PROCESSING);
        cvAnalysisRepository.save(analysis);

        aiService.analyzeJobMatch(analysis.getExtractedText(), request.getJobDescription())
                .thenAccept(result -> {
                    analysis.setJobMatchScore((String) result.getOrDefault("matchScore", ""));
                    analysis.setRecommendations((String) result.getOrDefault("suggestion", ""));
                    analysis.setStatus(AnalysisStatus.DONE);
                    cvAnalysisRepository.save(analysis);
                    log.info("İş uyğunluğu analizi tamamlandı: id={}", analysis.getId());
                })
                .exceptionally(ex -> {
                    log.error("İş uyğunluğu analizi uğursuz oldu: id={}, xəta={}", analysis.getId(), ex.getMessage());
                    analysis.setStatus(AnalysisStatus.FAILED);
                    analysis.setRecommendations("İş uyğunluğu analizi zamanı xəta baş verdi: " + ex.getMessage());
                    cvAnalysisRepository.save(analysis);
                    return null;
                });

        return toResponse(analysis);
    }

    public CompletableFuture<Map<String, Object>> generateTemplate(String skills, String experience, String language) {
        return aiService.generateCvTemplate(skills, experience, language);
    }

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("İstifadəçi tapılmadı"));
    }

    private AnalysisResponse toResponse(CvAnalysis analysis) {
        return AnalysisResponse.builder()
                .id(analysis.getId())
                .originalFileName(analysis.getOriginalFileName())
                .strengths(analysis.getStrengths())
                .improvements(analysis.getImprovements())
                .skills(analysis.getSkills())
                .professionalSummary(analysis.getProfessionalSummary())
                .atsScore(analysis.getAtsScore())
                .jobMatchScore(analysis.getJobMatchScore())
                .recommendations(analysis.getRecommendations())
                .status(analysis.getStatus().name())
                .createdAt(analysis.getCreatedAt())
                .build();
    }
}
