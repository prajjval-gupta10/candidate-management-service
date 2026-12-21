package com.candidatehub.dto;

import com.candidatehub.domain.CandidateSource;
import com.candidatehub.domain.CandidateStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Request payload for full replacement update of an existing candidate.
 */
@Schema(description = "Request payload to update an existing candidate")
public record UpdateCandidateRequest(
        @NotBlank(message = "First name is required")
        @Size(max = 100, message = "First name must not exceed 100 characters")
        String firstName,

        @NotBlank(message = "Last name is required")
        @Size(max = 100, message = "Last name must not exceed 100 characters")
        String lastName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid email address")
        @Size(max = 255, message = "Email must not exceed 255 characters")
        String email,

        @Size(max = 30, message = "Phone must not exceed 30 characters")
        @Pattern(regexp = "^$|^[+0-9()\\s-]{7,30}$", message = "Phone number format is invalid")
        String phone,

        @Size(max = 150, message = "Location must not exceed 150 characters")
        String location,

        @Size(max = 150, message = "Current title must not exceed 150 characters")
        String currentTitle,

        @Size(max = 150, message = "Current company must not exceed 150 characters")
        String currentCompany,

        @NotNull(message = "Years of experience is required")
        @Min(value = 0, message = "Years of experience must be at least 0")
        @Max(value = 70, message = "Years of experience must not exceed 70")
        Integer yearsOfExperience,

        @DecimalMin(value = "0.00", message = "Expected salary must be non-negative")
        @Digits(integer = 10, fraction = 2, message = "Expected salary must have at most 10 integer digits and 2 decimals")
        BigDecimal expectedSalary,

        @Pattern(regexp = "^$|^[A-Za-z]{3}$", message = "Currency must be a 3-letter ISO 4217 code")
        String currency,

        @Min(value = 0, message = "Notice period days must be at least 0")
        @Max(value = 365, message = "Notice period days must not exceed 365")
        Integer noticePeriodDays,

        LocalDate availableFrom,

        @NotNull(message = "Status is required")
        CandidateStatus status,

        @NotNull(message = "Source is required")
        CandidateSource source,

        @Size(max = 500, message = "LinkedIn URL must not exceed 500 characters")
        @Pattern(regexp = "^$|^https?://\\S+$", message = "LinkedIn URL must start with http:// or https://")
        String linkedinUrl,

        @Size(max = 500, message = "Resume URL must not exceed 500 characters")
        @Pattern(regexp = "^$|^https?://\\S+$", message = "Resume URL must start with http:// or https://")
        String resumeUrl,

        @Size(max = 2000, message = "Summary must not exceed 2000 characters")
        String summary,

        @Size(max = 50, message = "At most 50 skills can be attached to a candidate")
        List<@NotBlank(message = "Skill must not be blank")
             @Size(max = 80, message = "Each skill must not exceed 80 characters") String> skills,

        @Min(value = 0, message = "Version must be non-negative")
        Long version
) {
    @AssertTrue(message = "Currency is required when expectedSalary is provided")
    public boolean isCurrencyProvidedWithSalary() {
        return expectedSalary == null || (currency != null && !currency.isBlank());
    }
}
