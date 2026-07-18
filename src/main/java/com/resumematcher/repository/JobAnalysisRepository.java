package com.resumematcher.repository;

import com.resumematcher.entity.JobAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobAnalysisRepository extends JpaRepository<JobAnalysis, Long> {
    List<JobAnalysis> findByUserIdOrderByCreatedAtDesc(Long userId);
}
