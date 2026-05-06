package com.cvanalyzer.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class AiService {

    @Value("${groq.api.key}")
    private String apiKey;

    @Value("${groq.api.max-tokens}")
    private int maxTokens;

    // FIX #4: WebClient singleton — hər dəfə yenidən yaradılmır
    private final WebClient groqClient;
    private final ObjectMapper objectMapper;

    public AiService(WebClient.Builder webClientBuilder, ObjectMapper objectMapper) {
        this.groqClient = webClientBuilder
                .baseUrl("https://api.groq.com")
                .build();
        this.objectMapper = objectMapper;
    }

    // FIX #3: @Async metodlarda failedFuture — exceptionally bloku işləyir
    @Async
    public CompletableFuture<Map<String, Object>> analyzeCv(String cvText) {
        try {
            String prompt = buildCvAnalysisPrompt(cvText);
            String response = callGroqApi(prompt, maxTokens);
            Map<String, Object> result = parseJsonResponse(response);
            return CompletableFuture.completedFuture(result);
        } catch (Exception e) {
            log.error("analyzeCv xətası: {}", e.getMessage(), e);
            return CompletableFuture.failedFuture(e);
        }
    }

    @Async
    public CompletableFuture<Map<String, Object>> generateCvTemplate(String skills, String experience, String language) {
        try {
            String prompt = buildCvTemplatePrompt(skills, experience, language);
            String response = callGroqApi(prompt, maxTokens);
            Map<String, Object> result = parseJsonResponse(response);
            return CompletableFuture.completedFuture(result);
        } catch (Exception e) {
            log.error("generateCvTemplate xətası: {}", e.getMessage(), e);
            return CompletableFuture.failedFuture(e);
        }
    }

    @Async
    public CompletableFuture<Map<String, Object>> analyzeJobMatch(String cvText, String jobDescription) {
        try {
            String prompt = buildJobMatchPrompt(cvText, jobDescription);
            String response = callGroqApi(prompt, maxTokens);
            Map<String, Object> result = parseJsonResponse(response);
            return CompletableFuture.completedFuture(result);
        } catch (Exception e) {
            log.error("analyzeJobMatch xətası: {}", e.getMessage(), e);
            return CompletableFuture.failedFuture(e);
        }
    }

    public String callAi(String prompt) {
        return callGroqApi(prompt, maxTokens);
    }

    public String callAiWithLargeResponse(String prompt) {
        return callGroqApi(prompt, 8000);
    }

    // FIX #1: Null-check + timeout + proper exception handling
    @SuppressWarnings("unchecked")
    private String callGroqApi(String prompt, int tokens) {
        try {
            Map<String, Object> requestBody = Map.of(
                    "model", "llama-3.3-70b-versatile",
                    "max_tokens", tokens,
                    "messages", List.of(
                            Map.of("role", "user", "content", prompt)
                    )
            );

            Map response = groqClient.post()
                    .uri("/openai/v1/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .timeout(Duration.ofSeconds(60))
                    .block();

            if (response == null) {
                throw new RuntimeException("Groq API boş cavab qaytardı");
            }

            List<Map<String, Object>> choices = (List<Map<String, Object>>) response.get("choices");
            if (choices == null || choices.isEmpty()) {
                throw new RuntimeException("Groq API cavabında 'choices' sahəsi yoxdur və ya boşdur");
            }

            Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
            if (message == null) {
                throw new RuntimeException("Groq API cavabında 'message' sahəsi null-dır");
            }

            String content = (String) message.get("content");
            if (content == null || content.isBlank()) {
                throw new RuntimeException("Groq API cavabında 'content' boşdur");
            }

            return content;

        } catch (WebClientResponseException e) {
            log.error("Groq API HTTP xətası: status={}, body={}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new RuntimeException("Groq API xətası (" + e.getStatusCode() + "): " + e.getResponseBodyAsString(), e);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.error("Groq API gözlənilməz xəta: {}", e.getMessage(), e);
            throw new RuntimeException("Groq API ilə əlaqə zamanı xəta baş verdi: " + e.getMessage(), e);
        }
    }

    private String buildCvAnalysisPrompt(String cvText) {
        return """
                Aşağıdakı CV mətnini analiz et və YALNIZ JSON formatında cavab ver. Əgər JSON formatından kənar bir şey yazsan, cavab etibarsız sayılacaq.
                 Cavab mütləq valid JSON olmalıdır, heç bir markdown və izah olmamalıdır.
                
                CV mətni:
                %s
                
                Cavabı bu JSON formatında ver:
                {
                    "strengths": "CV-nin güclü cəhətlərini buraya yaz",
                    "improvements": "İnkişaf etdirilməli sahələri buraya yaz",
                    "skills": ["bacarıq1", "bacarıq2", "bacarıq3"],
                    "professionalSummary": "Peşəkar xülasəni buraya yaz",
                    "atsScore": "ATS skoru 0-100 arası rəqəm",
                    "recommendations": "Sahəyə görə fərdi tövsiyələri buraya yaz",
                    "detectedLanguage": "CV-nin dili (AZ/RU/EN)"
                }
                """.formatted(cvText);
    }

    private String buildCvTemplatePrompt(String skills, String experience, String language) {
        return """
            İstifadəçi üçün peşəkar CV şablonu yarat. YALNIZ JSON formatında cavab ver.
            
            Bacarıqlar: %s
            Təcrübə sahəsi: %s
            Dil: %s
            
            Cavabı bu JSON formatında ver:
            {
                "personalInfo": {
                    "name": "[Ad Soyad]",
                    "email": "[email@example.com]",
                    "phone": "[+994 XX XXX XX XX]",
                    "linkedin": "[linkedin.com/in/username]"
                },
                "summary": "Peşəkar xülasə mətni buraya",
                "experience": [
                    {
                        "position": "[Vəzifə adı]",
                        "company": "[Şirkət adı]",
                        "duration": "[2020 - 2024]",
                        "responsibilities": ["Məsuliyyət 1", "Məsuliyyət 2"]
                    }
                ],
                "skills": ["bacarıq1", "bacarıq2"],
                "education": [
                    {
                        "degree": "[Təhsil dərəcəsi]",
                        "university": "[Universitet adı]",
                        "year": "[2016 - 2020]"
                    }
                ],
                "recommendations": "CV-ni gücləndirmək üçün tövsiyələr"
            }
            """.formatted(skills, experience, language);
    }

    private String buildJobMatchPrompt(String cvText, String jobDescription) {
        return """
                CV və iş elanını müqayisə et. YALNIZ JSON formatında cavab ver.
                
                CV:
                %s
                
                İş elanı:
                %s
                
                Cavabı bu JSON formatında ver:
                {
                    "matchScore": "Uyğunluq faizi 0-100",
                    "missingKeywords": ["əksik açar söz 1", "əksik açar söz 2"],
                    "matchedKeywords": ["uyğun açar söz 1", "uyğun açar söz 2"],
                    "suggestion": "Uyğunluğu artırmaq üçün tövsiyələr"
                }
                """.formatted(cvText, jobDescription);
    }

    // FIX #2: Parse xətasını səssiz udmaq əvəzinə exception at
    // FIX #2b: Regex ilə daha güvənli markdown təmizləmə
    @SuppressWarnings("unchecked")
    private Map<String, Object> parseJsonResponse(String jsonText) {
        if (jsonText == null || jsonText.isBlank()) {
            throw new RuntimeException("AI-dan boş cavab gəldi");
        }

        String cleaned = jsonText.trim();

        // Regex ilə bütün ```json ... ``` və ``` ... ``` blokları təmizlə
        Pattern codeBlock = Pattern.compile("```(?:json)?\\s*([\\s\\S]*?)```", Pattern.MULTILINE);
        Matcher matcher = codeBlock.matcher(cleaned);
        if (matcher.find()) {
            cleaned = matcher.group(1).trim();
        } else {
            // Sadəcə başdakı/sondakı ``` işarələrini sil
            cleaned = cleaned.replaceAll("^```(?:json)?\\s*", "").replaceAll("\\s*```$", "").trim();
        }

        try {
            return objectMapper.readValue(cleaned, Map.class);
        } catch (Exception e) {
            log.error("JSON parse xətası. Gələn cavab:\n{}", jsonText);
            throw new RuntimeException("AI cavabı gözlənilən JSON formatında deyil: " + e.getMessage());
        }
    }

}
