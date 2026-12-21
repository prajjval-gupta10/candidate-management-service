package com.candidatehub.dto;

import com.candidatehub.domain.CandidateSource;
import com.candidatehub.domain.CandidateStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * API representation of a candidate profile.
 */
@Schema(description = "Candidate profile response")
public record CandidateResponse(
        UUID id,
        String firstName,
        String lastName,
        String fullName,
        String email,
        String phone,
        String location,
        String currentTitle,
        String currentCompany,
        Integer yearsOfExperience,
        BigDecimal expectedSalary,
        String currency,
        Integer noticePeriodDays,
        LocalDate availableFrom,
        CandidateStatus status,
        CandidateSource source,
        String linkedinUrl,
        String resumeUrl,
        String summary,
        List<String> skills,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {
}
