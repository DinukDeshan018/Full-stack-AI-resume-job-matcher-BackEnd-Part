package com.resumematcher.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A dependency-free "AI" implementation so the app is fully runnable without any API key.
 * It does simple keyword overlap scoring between the resume and the job description.
 *
 * Once you have a real Anthropic or OpenAI API key:
 *   1. Set app.ai.provider=anthropic (or openai) in application.properties
 *   2. Implement a new class (e.g. AnthropicAiAnalysisServiceImpl) implementing AiAnalysisService
 *   3. Mark this class with @ConditionalOnProperty(name = "app.ai.provider", havingValue = "mock")
 *      and do the same for the real implementation with havingValue = "anthropic"
 * No controller/service code needs to change - that's the point of the interface.
 */
@Service
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "mock", matchIfMissing = true)
public class MockAiAnalysisServiceImpl implements AiAnalysisService {

    @Value("${app.ai.provider:mock}")
    private String provider;

    // A small curated list of common software engineering skills/keywords to look for.
    private static final List<String> SKILL_DICTIONARY = List.of(
            "java", "spring boot", "spring security", "hibernate", "jpa", "rest api",
            "angular", "react", "javascript", "typescript", "mysql", "postgresql",
            "mongodb", "docker", "kubernetes", "aws", "azure", "git", "github",
            "microservices", "kafka", "rabbitmq", "redis", "junit", "maven", "gradle",
            "ci/cd", "jenkins", "agile", "scrum", "html", "css", "python", "node.js",
            "graphql", "websocket", "oauth", "jwt", "unit testing", "system design"
    );

    @Override
    public AiAnalysisResult analyze(String resumeText, String jobDescription) {
        String resumeLower = normalize(resumeText);
        String jobLower = normalize(jobDescription);

        Set<String> jobKeywords = extractKeywords(jobLower);
        Set<String> resumeKeywords = extractKeywords(resumeLower);

        Set<String> matched = new TreeSet<>();
        Set<String> missing = new TreeSet<>();

        for (String keyword : jobKeywords) {
            if (resumeKeywords.contains(keyword)) {
                matched.add(keyword);
            } else {
                missing.add(keyword);
            }
        }

        int score;
        if (jobKeywords.isEmpty()) {
            score = 50; // no recognizable keywords in the JD, neutral score
        } else {
            score = (int) Math.round((matched.size() * 100.0) / jobKeywords.size());
        }
        score = Math.max(5, Math.min(97, score)); // keep it in a believable range

        List<String> suggestions = buildSuggestions(missing, score);

        return new AiAnalysisResult(score, new ArrayList<>(missing), suggestions);
    }

    private String normalize(String text) {
        return text == null ? "" : text.toLowerCase();
    }

    private Set<String> extractKeywords(String text) {
        Set<String> found = new LinkedHashSet<>();
        for (String skill : SKILL_DICTIONARY) {
            Pattern pattern = Pattern.compile(Pattern.quote(skill));
            Matcher matcher = pattern.matcher(text);
            if (matcher.find()) {
                found.add(skill);
            }
        }
        return found;
    }

    private List<String> buildSuggestions(Set<String> missing, int score) {
        List<String> suggestions = new ArrayList<>();

        if (missing.isEmpty()) {
            suggestions.add("Great coverage! Your resume already mentions the key skills this job is looking for.");
        } else {
            String topMissing = missing.stream().limit(5).collect(Collectors.joining(", "));
            suggestions.add("Consider adding these keywords if you have genuine experience with them: " + topMissing + ".");
        }

        if (score < 50) {
            suggestions.add("Your match score is on the lower side. Tailor your resume's skills and project descriptions to mirror the exact terms used in this job description.");
        } else if (score < 80) {
            suggestions.add("Decent match. Quantify your project outcomes (e.g. \"reduced API response time by 30%\") to stand out further.");
        } else {
            suggestions.add("Strong match. Make sure your most relevant experience appears near the top of your resume so it's seen first.");
        }

        suggestions.add("This analysis is running in mock mode (no external AI key configured) - scoring is based on keyword overlap, not full semantic understanding.");

        return suggestions;
    }
}
