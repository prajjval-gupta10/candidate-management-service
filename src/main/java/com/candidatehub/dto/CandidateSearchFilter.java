package com.candidatehub.dto;

import com.candidatehub.domain.CandidateSource;
import com.candidatehub.domain.CandidateStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Multi-criteria search and filter parameters for querying candidates.
 */
public record CandidateSearchFilter(
        String query,
        Set<CandidateStatus> statuses,
        Set<CandidateSource> sources,
        String location,
        Integer minExperience,
        Integer maxExperience,
        BigDecimal minExpectedSalary,
        BigDecimal maxExpectedSalary,
        String currency,
        LocalDate availableFromBefore,
        List<String> skills,
        SkillMatchMode skillMatchMode
) {
    public SkillMatchMode effectiveSkillMatchMode() {
        return skillMatchMode != null ? skillMatchMode : SkillMatchMode.ALL;
    }
}
