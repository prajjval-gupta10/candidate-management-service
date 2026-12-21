package com.candidatehub.dto;

import com.candidatehub.domain.CandidateStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for updating only a candidate's pipeline status.
 */
@Schema(description = "Request payload to transition a candidate's status")
public record PatchCandidateStatusRequest(
        @NotNull(message = "Status is required")
        CandidateStatus status,

        @Min(value = 0, message = "Version must be non-negative")
        Long version
) {
}
