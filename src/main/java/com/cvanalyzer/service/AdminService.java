package com.cvanalyzer.service;

import com.cvanalyzer.model.AnalysisStatus;
import com.cvanalyzer.model.CvAnalysis;
import com.cvanalyzer.model.User;
import com.cvanalyzer.repository.CvAnalysisRepository;
import com.cvanalyzer.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final CvAnalysisRepository cvAnalysisRepository;

    @Value("${admin.allowed-emails:}")
    private List<String> adminAllowedEmails;

    public Map<String, Object> getStats() {
        ensureAdmin();
        List<CvAnalysis> analyses = cvAnalysisRepository.findAll();

        long done = analyses.stream().filter(a -> a.getStatus() == AnalysisStatus.DONE).count();
        long processing = analyses.stream().filter(a -> a.getStatus() == AnalysisStatus.PROCESSING).count();
        long failed = analyses.stream().filter(a -> a.getStatus() == AnalysisStatus.FAILED).count();

        List<Integer> atsScores = analyses.stream()
                .map(CvAnalysis::getAtsScore)
                .filter(v -> v != null && !v.isBlank())
                .map(this::toIntOrZero)
                .filter(v -> v > 0)
                .toList();
        int avgAts = atsScores.isEmpty() ? 0 : (int) atsScores.stream().mapToInt(Integer::intValue).average().orElse(0);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("users", userRepository.count());
        stats.put("analyses", analyses.size());
        stats.put("done", done);
        stats.put("processing", processing);
        stats.put("failed", failed);
        stats.put("avgAts", avgAts);
        return stats;
    }

    public List<Map<String, Object>> getUsers() {
        ensureAdmin();
        Map<String, Long> cvCountByUserId = cvAnalysisRepository.findAll().stream()
                .filter(a -> a.getUser() != null)
                .collect(Collectors.groupingBy(a -> a.getUser().getId(), Collectors.counting()));

        Set<String> admins = adminAllowedEmails.stream()
                .map(String::trim)
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        return userRepository.findAll().stream()
                .map(user -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", user.getId());
                    item.put("fullName", user.getFullName());
                    item.put("email", user.getEmail());
                    item.put("createdAt", user.getCreatedAt());
                    item.put("cvCount", cvCountByUserId.getOrDefault(user.getId(), 0L));
                    item.put("role", admins.contains(user.getEmail().toLowerCase()) ? "ADMIN" : "USER");
                    return item;
                })
                .toList();
    }

    public List<Map<String, Object>> getAnalyses() {
        ensureAdmin();
        return cvAnalysisRepository.findTop100ByOrderByCreatedAtDesc().stream()
                .map(analysis -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", analysis.getId());
                    item.put("originalFileName", analysis.getOriginalFileName());
                    item.put("status", analysis.getStatus());
                    item.put("atsScore", analysis.getAtsScore());
                    item.put("jobMatchScore", analysis.getJobMatchScore());
                    item.put("createdAt", analysis.getCreatedAt());
                    item.put("userEmail", analysis.getUser() != null ? analysis.getUser().getEmail() : null);
                    item.put("userFullName", analysis.getUser() != null ? analysis.getUser().getFullName() : null);
                    return item;
                })
                .toList();
    }

    private void ensureAdmin() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Istifadeci tapilmadi"));

        boolean isAllowed = adminAllowedEmails.stream()
                .map(String::trim)
                .anyMatch(e -> e.equalsIgnoreCase(user.getEmail()));
        if (!isAllowed) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin icazesi yoxdur");
        }
    }

    private int toIntOrZero(String val) {
        try {
            return Integer.parseInt(val.replaceAll("[^0-9]", ""));
        } catch (Exception e) {
            return 0;
        }
    }
}
