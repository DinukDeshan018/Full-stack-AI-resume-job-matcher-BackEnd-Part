package com.resumematcher.controller;

import com.resumematcher.dto.UserSummary;
import com.resumematcher.entity.User;
import com.resumematcher.repository.JobAnalysisRepository;
import com.resumematcher.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Admin-only endpoints. Access is restricted via SecurityConfig ("/api/admin/**" -> hasRole("ADMIN")).
 * The first user to register in the app is automatically made ADMIN (see AuthService) so you have
 * someone to log in as without needing a separate seeding step.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserRepository userRepository;
    private final JobAnalysisRepository jobAnalysisRepository;

    @GetMapping("/users")
    public ResponseEntity<List<UserSummary>> listUsers() {
        List<User> users = userRepository.findAll();

        List<UserSummary> summaries = users.stream()
                .map(u -> UserSummary.builder()
                        .id(u.getId())
                        .fullName(u.getFullName())
                        .email(u.getEmail())
                        .role(u.getRole().name())
                        .createdAt(u.getCreatedAt())
                        .totalAnalyses(jobAnalysisRepository.findByUserIdOrderByCreatedAtDesc(u.getId()).size())
                        .build())
                .toList();

        return ResponseEntity.ok(summaries);
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Long>> stats() {
        long totalUsers = userRepository.count();
        long totalAnalyses = jobAnalysisRepository.findAll().size();
        return ResponseEntity.ok(Map.of(
                "totalUsers", totalUsers,
                "totalAnalyses", totalAnalyses
        ));
    }
}
