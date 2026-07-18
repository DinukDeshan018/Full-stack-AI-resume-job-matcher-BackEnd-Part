package com.resumematcher.service;

import com.resumematcher.dto.AnalysisResponse;
import com.resumematcher.entity.JobAnalysis;
import com.resumematcher.entity.Resume;
import com.resumematcher.entity.User;
import com.resumematcher.exception.ApiException;
import com.resumematcher.repository.JobAnalysisRepository;
import com.resumematcher.repository.ResumeRepository;
import com.resumematcher.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ResumeService {

    private final ResumeRepository resumeRepository;
    private final JobAnalysisRepository jobAnalysisRepository;
    private final UserRepository userRepository;
    private final PdfExtractionService pdfExtractionService;
    private final AiAnalysisService aiAnalysisService;
    private final PdfReportService pdfReportService;

    @Transactional
    public Long uploadResume(String userEmail, MultipartFile file) {
        User user = getUser(userEmail);
        String extractedText = pdfExtractionService.extractText(file);

        Resume resume = Resume.builder()
                .user(user)
                .originalFileName(file.getOriginalFilename())
                .extractedText(extractedText)
                .build();

        return resumeRepository.save(resume).getId();
    }

    @Transactional
    public AnalysisResponse analyze(String userEmail, Long resumeId, String jobDescription) {
        User user = getUser(userEmail);

        Resume resume = resumeRepository.findById(resumeId)
                .orElseThrow(() -> new ApiException("Resume not found", HttpStatus.NOT_FOUND));

        if (!resume.getUser().getId().equals(user.getId())) {
            throw new ApiException("You do not have access to this resume", HttpStatus.FORBIDDEN);
        }

        AiAnalysisService.AiAnalysisResult result = aiAnalysisService.analyze(resume.getExtractedText(), jobDescription);

        JobAnalysis analysis = JobAnalysis.builder()
                .user(user)
                .resume(resume)
                .jobDescription(jobDescription)
                .matchScore(result.matchScore())
                .missingKeywords(String.join(",", result.missingKeywords()))
                .suggestions(String.join("|||", result.suggestions()))
                .build();

        jobAnalysisRepository.save(analysis);

        return toResponse(analysis);
    }

    public List<AnalysisResponse> getHistory(String userEmail) {
        User user = getUser(userEmail);
        return jobAnalysisRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public byte[] exportAnalysisPdf(String userEmail, Long analysisId) {
        User user = getUser(userEmail);

        JobAnalysis analysis = jobAnalysisRepository.findById(analysisId)
                .orElseThrow(() -> new ApiException("Analysis not found", HttpStatus.NOT_FOUND));

        if (!analysis.getUser().getId().equals(user.getId())) {
            throw new ApiException("You do not have access to this analysis", HttpStatus.FORBIDDEN);
        }

        return pdfReportService.generateReport(analysis);
    }

    private AnalysisResponse toResponse(JobAnalysis analysis) {
        return AnalysisResponse.builder()
                .id(analysis.getId())
                .matchScore(analysis.getMatchScore())
                .missingKeywords(splitOrEmpty(analysis.getMissingKeywords(), ","))
                .suggestions(splitOrEmpty(analysis.getSuggestions(), "\\|\\|\\|"))
                .createdAt(analysis.getCreatedAt())
                .build();
    }

    private List<String> splitOrEmpty(String value, String delimiter) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.asList(value.split(delimiter));
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ApiException("User not found", HttpStatus.NOT_FOUND));
    }
}
