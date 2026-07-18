package com.resumematcher.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AnalysisRequest {

    @NotBlank(message = "Job description is required")
    private String jobDescription;
}
