package com.resumematcher.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumematcher.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Real AI-backed implementation calling Google's Gemini API (generateContent).
 * Activated only when app.ai.provider=gemini in application.properties.
 * Get a free API key at https://aistudio.google.com/apikey
 */
@Service
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "gemini")
public class GeminiAiAnalysisServiceImpl implements AiAnalysisService {

    @Value("${app.ai.api-key}")
    private String apiKey;

    // gemini-flash-latest is an alias Google keeps pointed at their current stable
    // Flash model, so it survives model deprecations without needing a code change.
    @Value("${app.ai.model:gemini-flash-latest}")
    private String model;

    private final RestClient restClient = RestClient.create();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public AiAnalysisResult analyze(String resumeText, String jobDescription) {
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent";
        String prompt = buildPrompt(resumeText, jobDescription);

        Map<String, Object> requestBody = Map.of(
                "contents", List.of(
                        Map.of("role", "user", "parts", List.of(Map.of("text", prompt)))
                )
        );

        // Google's Gemini free tier occasionally returns 503 "high demand" under load.
        // This is transient, so retry a few times with a short backoff before giving up.
        int maxAttempts = 3;
        long backoffMillis = 1500;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                String rawResponse = restClient.post()
                        .uri(url)
                        .header("x-goog-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .body(String.class);

                return parseGeminiResponse(rawResponse);

            } catch (HttpServerErrorException.ServiceUnavailable e) {
                if (attempt == maxAttempts) {
                    throw new ApiException(
                            "Gemini is temporarily overloaded (503) after " + maxAttempts + " attempts. Please try again in a moment.",
                            HttpStatus.SERVICE_UNAVAILABLE);
                }
                try {
                    Thread.sleep(backoffMillis * attempt); // simple linear backoff: 1.5s, 3s
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new ApiException("AI analysis was interrupted", HttpStatus.INTERNAL_SERVER_ERROR);
                }
            } catch (Exception e) {
                throw new ApiException("AI analysis failed: " + e.getMessage(), HttpStatus.BAD_GATEWAY);
            }
        }

        // Unreachable, but required for compilation.
        throw new ApiException("AI analysis failed after retries", HttpStatus.SERVICE_UNAVAILABLE);
    }

    private String buildPrompt(String resumeText, String jobDescription) {
        return """
                You are comparing a resume against a job description for a software engineering role.

                Resume:
                %s

                Job description:
                %s

                Respond with ONLY a raw JSON object (no markdown, no code fences, no preamble) in this exact shape:
                {
                  "matchScore": <integer 0-100>,
                  "missingKeywords": ["keyword1", "keyword2", ...],
                  "suggestions": ["suggestion1", "suggestion2", ...]
                }
                """.formatted(truncate(resumeText, 6000), truncate(jobDescription, 3000));
    }

    private String truncate(String text, int maxChars) {
        if (text == null) return "";
        return text.length() > maxChars ? text.substring(0, maxChars) : text;
    }

    /**
     * Gemini's response shape: { "candidates": [ { "content": { "parts": [ { "text": "...json..." } ] } } ] }
     */
    private AiAnalysisResult parseGeminiResponse(String rawResponse) {
        try {
            JsonNode root = objectMapper.readTree(rawResponse);

            String text = root.path("candidates").path(0)
                    .path("content").path("parts").path(0)
                    .path("text").asText();

            text = text.trim()
                    .replaceAll("^```json", "")
                    .replaceAll("^```", "")
                    .replaceAll("```$", "")
                    .trim();

            JsonNode resultJson = objectMapper.readTree(text);

            int matchScore = resultJson.path("matchScore").asInt(0);

            List<String> missingKeywords = new ArrayList<>();
            resultJson.path("missingKeywords").forEach(node -> missingKeywords.add(node.asText()));

            List<String> suggestions = new ArrayList<>();
            resultJson.path("suggestions").forEach(node -> suggestions.add(node.asText()));

            return new AiAnalysisResult(matchScore, missingKeywords, suggestions);

        } catch (Exception e) {
            throw new ApiException("Could not parse AI response: " + e.getMessage(), HttpStatus.BAD_GATEWAY);
        }
    }
}
