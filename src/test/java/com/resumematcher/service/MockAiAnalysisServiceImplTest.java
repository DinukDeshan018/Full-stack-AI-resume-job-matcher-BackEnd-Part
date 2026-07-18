package com.resumematcher.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the keyword-overlap scoring logic used when no external AI provider is configured.
 */
class MockAiAnalysisServiceImplTest {

    private final MockAiAnalysisServiceImpl service = new MockAiAnalysisServiceImpl();

    @Test
    @DisplayName("Resume covering all job keywords should score high with no missing keywords")
    void fullMatchScoresHighWithNoMissingKeywords() {
        String resume = "Experienced in Java, Spring Boot, Spring Security, MySQL, REST API and Hibernate/JPA.";
        String jobDescription = "Looking for a Java developer with Spring Boot and MySQL experience.";

        AiAnalysisService.AiAnalysisResult result = service.analyze(resume, jobDescription);

        assertTrue(result.matchScore() >= 80, "Expected a high match score, got " + result.matchScore());
        assertTrue(result.missingKeywords().isEmpty(), "Expected no missing keywords");
    }

    @Test
    @DisplayName("Resume with no overlapping keywords should score low and list all job keywords as missing")
    void noOverlapScoresLowWithAllKeywordsMissing() {
        String resume = "Experienced painter and interior designer with a passion for color theory.";
        String jobDescription = "Looking for a candidate skilled in Docker, Kubernetes, and AWS.";

        AiAnalysisService.AiAnalysisResult result = service.analyze(resume, jobDescription);

        assertTrue(result.matchScore() <= 20, "Expected a low match score, got " + result.matchScore());
        assertEquals(3, result.missingKeywords().size());
        assertTrue(result.missingKeywords().contains("docker"));
        assertTrue(result.missingKeywords().contains("kubernetes"));
        assertTrue(result.missingKeywords().contains("aws"));
    }

    @Test
    @DisplayName("Partial keyword overlap should produce a score strictly between 0 and 100")
    void partialOverlapScoresInMiddleRange() {
        String resume = "Backend developer skilled in Java and MySQL.";
        String jobDescription = "Seeking a Java developer familiar with MySQL, Docker, and Kubernetes.";

        AiAnalysisService.AiAnalysisResult result = service.analyze(resume, jobDescription);

        assertTrue(result.matchScore() > 0 && result.matchScore() < 100);
        assertTrue(result.missingKeywords().contains("docker"));
        assertTrue(result.missingKeywords().contains("kubernetes"));
        assertFalse(result.missingKeywords().contains("java"));
        assertFalse(result.missingKeywords().contains("mysql"));
    }

    @Test
    @DisplayName("A job description with no recognizable keywords should return a neutral score")
    void jobDescriptionWithNoRecognizedKeywordsReturnsNeutralScore() {
        String resume = "Experienced in Java and Spring Boot.";
        String jobDescription = "We need someone friendly, punctual, and a great communicator.";

        AiAnalysisService.AiAnalysisResult result = service.analyze(resume, jobDescription);

        assertEquals(50, result.matchScore());
        assertTrue(result.missingKeywords().isEmpty());
    }

    @Test
    @DisplayName("Suggestions should always be non-empty and mention mock mode")
    void suggestionsAreAlwaysProvided() {
        AiAnalysisService.AiAnalysisResult result = service.analyze("Java developer", "Looking for a Python developer");

        assertFalse(result.suggestions().isEmpty());
        assertTrue(result.suggestions().stream().anyMatch(s -> s.toLowerCase().contains("mock mode")));
    }

    @Test
    @DisplayName("Match score should always stay within the believable 5-97 range")
    void matchScoreIsAlwaysClampedToBelievableRange() {
        // Every job keyword present -> would mathematically be 100, but should be clamped to 97.
        String resume = "java spring boot spring security hibernate jpa rest api";
        String jobDescription = "java spring boot spring security hibernate jpa rest api";

        AiAnalysisService.AiAnalysisResult result = service.analyze(resume, jobDescription);

        assertTrue(result.matchScore() <= 97);
        assertTrue(result.matchScore() >= 5);
    }
}
