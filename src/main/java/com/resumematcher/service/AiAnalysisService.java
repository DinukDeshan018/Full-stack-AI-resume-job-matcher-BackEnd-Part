package com.resumematcher.service;

/**
 * Contract for any AI provider used to compare a resume against a job description.
 * Swap the implementation (see application.properties: app.ai.provider) to move
 * from the mock implementation to a real Anthropic/OpenAI backed one without
 * touching any calling code.
 */
public interface AiAnalysisService {
    AiAnalysisResult analyze(String resumeText, String jobDescription);

    record AiAnalysisResult(int matchScore, java.util.List<String> missingKeywords, java.util.List<String> suggestions) {}
}
