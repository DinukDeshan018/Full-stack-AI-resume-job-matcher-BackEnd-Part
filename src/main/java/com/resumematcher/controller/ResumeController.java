package com.resumematcher.controller;

import com.resumematcher.dto.AnalysisRequest;
import com.resumematcher.dto.AnalysisResponse;
import com.resumematcher.service.ResumeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/resume")
@RequiredArgsConstructor
public class ResumeController {

    private final ResumeService resumeService;

    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    public ResponseEntity<Map<String, Long>> upload(@AuthenticationPrincipal UserDetails principal,
                                                      @RequestParam("file") MultipartFile file) {
        Long resumeId = resumeService.uploadResume(principal.getUsername(), file);
        return ResponseEntity.ok(Map.of("resumeId", resumeId));
    }

    @PostMapping("/{resumeId}/analyze")
    public ResponseEntity<AnalysisResponse> analyze(@AuthenticationPrincipal UserDetails principal,
                                                      @PathVariable Long resumeId,
                                                      @Valid @RequestBody AnalysisRequest request) {
        AnalysisResponse response = resumeService.analyze(principal.getUsername(), resumeId, request.getJobDescription());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/history")
    public ResponseEntity<List<AnalysisResponse>> history(@AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(resumeService.getHistory(principal.getUsername()));
    }

    @GetMapping("/{analysisId}/export-pdf")
    public ResponseEntity<byte[]> exportPdf(@AuthenticationPrincipal UserDetails principal,
                                              @PathVariable Long analysisId) {
        byte[] pdfBytes = resumeService.exportAnalysisPdf(principal.getUsername(), analysisId);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"resume-match-report-" + analysisId + ".pdf\"")
                .body(pdfBytes);
    }
}
