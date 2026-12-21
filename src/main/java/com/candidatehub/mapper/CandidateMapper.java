package com.candidatehub.mapper;

import com.candidatehub.domain.Candidate;
import com.candidatehub.domain.CandidateSkill;
import com.candidatehub.domain.CandidateSource;
import com.candidatehub.domain.CandidateStatus;
import com.candidatehub.dto.CandidateResponse;
import com.candidatehub.dto.CreateCandidateRequest;
import com.candidatehub.dto.UpdateCandidateRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * Maps between API DTOs and the {@link Candidate} domain entity while normalizing fields.
 */
@Component
public class CandidateMapper {

    public Candidate toEntity(CreateCandidateRequest request) {
        Candidate candidate = new Candidate();
        CandidateStatus initialStatus = request.status() != null ? request.status() : CandidateStatus.NEW;
        applyProfileFields(
                candidate,
                request.firstName(),
                request.lastName(),
                request.email(),
                request.phone(),
                request.location(),
                request.currentTitle(),
                request.currentCompany(),
                request.yearsOfExperience(),
                request.expectedSalary(),
                request.currency(),
                request.noticePeriodDays(),
                request.availableFrom(),
                initialStatus,
                request.source(),
                request.linkedinUrl(),
                request.resumeUrl(),
                request.summary(),
                request.skills()
        );
        return candidate;
    }

    public void updateEntity(Candidate candidate, UpdateCandidateRequest request) {
        applyProfileFields(
                candidate,
                request.firstName(),
                request.lastName(),
                request.email(),
                request.phone(),
                request.location(),
                request.currentTitle(),
                request.currentCompany(),
                request.yearsOfExperience(),
                request.expectedSalary(),
                request.currency(),
                request.noticePeriodDays(),
                request.availableFrom(),
                request.status(),
                request.source(),
                request.linkedinUrl(),
                request.resumeUrl(),
                request.summary(),
                request.skills()
        );
    }

    public CandidateResponse toResponse(Candidate candidate) {
        List<String> skills = candidate.getSkills().stream()
                .map(CandidateSkill::getSkillName)
                .toList();

        return new CandidateResponse(
                candidate.getId(),
                candidate.getFirstName(),
                candidate.getLastName(),
                candidate.getFirstName() + " " + candidate.getLastName(),
                candidate.getEmail(),
                candidate.getPhone(),
                candidate.getLocation(),
                candidate.getCurrentTitle(),
                candidate.getCurrentCompany(),
                candidate.getYearsOfExperience(),
                candidate.getExpectedSalary(),
                candidate.getCurrency(),
                candidate.getNoticePeriodDays(),
                candidate.getAvailableFrom(),
                candidate.getStatus(),
                candidate.getSource(),
                candidate.getLinkedinUrl(),
                candidate.getResumeUrl(),
                candidate.getSummary(),
                skills,
                candidate.getCreatedAt(),
                candidate.getUpdatedAt(),
                candidate.getVersion()
        );
    }

    public String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private void applyProfileFields(
            Candidate candidate,
            String firstName,
            String lastName,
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
            List<String> skills) {

        candidate.setFirstName(firstName.trim());
        candidate.setLastName(lastName.trim());
        candidate.setEmail(normalizeEmail(email));
        candidate.setPhone(trimToNull(phone));
        candidate.setLocation(trimToNull(location));
        candidate.setCurrentTitle(trimToNull(currentTitle));
        candidate.setCurrentCompany(trimToNull(currentCompany));
        candidate.setYearsOfExperience(yearsOfExperience);
        candidate.setExpectedSalary(expectedSalary);
        candidate.setCurrency(normalizeCurrency(currency));
        candidate.setNoticePeriodDays(noticePeriodDays);
        candidate.setAvailableFrom(availableFrom);
        candidate.setStatus(status);
        candidate.setSource(source);
        candidate.setLinkedinUrl(trimToNull(linkedinUrl));
        candidate.setResumeUrl(trimToNull(resumeUrl));
        candidate.setSummary(trimToNull(summary));
        candidate.replaceSkills(skills);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String normalizeCurrency(String currency) {
        String trimmed = trimToNull(currency);
        return trimmed == null ? null : trimmed.toUpperCase(Locale.ROOT);
    }
}
