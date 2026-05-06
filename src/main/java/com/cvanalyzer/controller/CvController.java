package com.cvanalyzer.controller;

import com.cvanalyzer.dto.AnalysisResponse;
import com.cvanalyzer.dto.JobMatchRequest;
import com.cvanalyzer.dto.PlanRequest;
import com.cvanalyzer.service.AiService;
import com.cvanalyzer.service.CvService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/cv")
@RequiredArgsConstructor
public class CvController {

    private final CvService cvService;
    private final AiService aiService;


    @PostMapping("/upload")
    public ResponseEntity<AnalysisResponse> upload(
            @RequestParam("file") MultipartFile file) throws Exception {
        return ResponseEntity.ok(cvService.uploadAndAnalyze(file));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AnalysisResponse> getAnalysis(@PathVariable String id) {
        return ResponseEntity.ok(cvService.getAnalysis(id));
    }

    @GetMapping(value = "/my", produces = "application/json")
    public ResponseEntity<List<AnalysisResponse>> getMyAnalyses() {
        return ResponseEntity.ok(cvService.getMyAnalyses());
    }

    @PostMapping("/job-match")
    public ResponseEntity<AnalysisResponse> jobMatch(@Valid @RequestBody JobMatchRequest request) throws Exception {
        return ResponseEntity.ok(cvService.analyzeJobMatch(request));
    }

    // FIX #5: ai-chat endpointinə try-catch əlavə edildi
    @PostMapping("/ai-chat")
    public ResponseEntity<Map<String, Object>> aiChat(@RequestBody Map<String, String> body) {
        String prompt = body.get("prompt");
        if (prompt == null || prompt.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "prompt boş ola bilməz"));
        }
        try {
            boolean large = "true".equals(body.get("large"));
            String result = large ? aiService.callAiWithLargeResponse(prompt) : aiService.callAi(prompt);
            return ResponseEntity.ok(Map.of("text", result));
        } catch (Exception e) {
            log.error("ai-chat xətası: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "AI cavab verərkən xəta baş verdi: " + e.getMessage()));
        }
    }



    @GetMapping("/template")
    public ResponseEntity<Map<String, Object>> generateTemplate(
            @RequestParam String skills,
            @RequestParam String experience,
            @RequestParam(defaultValue = "AZ") String language) throws Exception {
        return ResponseEntity.ok(cvService.generateTemplate(skills, experience, language).get());
    }
}
