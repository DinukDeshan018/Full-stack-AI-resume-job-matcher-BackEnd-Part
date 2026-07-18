package com.resumematcher.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumematcher.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Real AI-backed implementation, calling the Anthropic Messages API.
 * Activated only when app.ai.provider=anthropic in application.properties.
 * Uses Spring's RestClient (built into spring-web, no extra dependency needed).
 */
@Service
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "anthropic")
public class AnthropicAiAnalysisServiceImpl implements AiAnalysisService {

    private static final String ANTHROPIC_URL = "https://api.anthropic.com/v1/messages";
    private static final String ANTHROPIC_VERSION = "2023-06-01";

    @Value("${app.ai.api-key}")
    private String apiKey;

    @Value("${app.ai.model:claude-sonnet-5}")
    private String model;

    private final RestClient restClient = RestClient.create();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public AiAnalysisResult analyze(String resumeText, String jobDescription) {
        String prompt = buildPrompt(resumeText, jobDescription);

        Map<String, Object> requestBody = Map.of(
                "model", model,
                "max_tokens", 1024,
                "messages", List.of(Map.of("role", "user", "content", prompt))
        );

        try {
            String rawResponse = restClient.post()
                    .uri(ANTHROPIC_URL)
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", ANTHROPIC_VERSION)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);

            return parseClaudeResponse(rawResponse);

        } catch (Exception e) {
            throw new ApiException("AI analysis failed: " + e.getMessage(), HttpStatus.BAD_GATEWAY);
        }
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
     * Claude's response arrives as: { "content": [ { "type": "text", "text": "...json here..." } ], ... }
     * We pull out the text block, then parse the JSON payload the model was instructed to return.
     */
    private AiAnalysisResult parseClaudeResponse(String rawResponse) {
        try {
            JsonNode root = objectMapper.readTree(rawResponse);
            JsonNode contentArray = root.path("content");

            StringBuilder textBuilder = new StringBuilder();
            for (JsonNode block : contentArray) {
                if ("text".equals(block.path("type").asText())) {
                    textBuilder.append(block.path("text").asText());
                }
            }

            String text = textBuilder.toString().trim();
            // Defensive: strip markdown code fences if the model added them anyway.
            text = text.replaceAll("^```json", "").replaceAll("^```", "").replaceAll("```$", "").trim();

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
