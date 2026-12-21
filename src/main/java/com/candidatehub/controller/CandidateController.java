package com.candidatehub.controller;

import com.candidatehub.domain.CandidateSource;
import com.candidatehub.domain.CandidateStatus;
import com.candidatehub.dto.CandidateResponse;
import com.candidatehub.dto.CandidateSearchFilter;
import com.candidatehub.dto.CreateCandidateRequest;
import com.candidatehub.dto.PagedResponse;
import com.candidatehub.dto.PatchCandidateStatusRequest;
import com.candidatehub.dto.SkillMatchMode;
import com.candidatehub.dto.UpdateCandidateRequest;
import com.candidatehub.service.CandidateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * REST controller exposing CRUD, search, and multi-criteria filtering endpoints for candidates.
 */
@RestController
@RequestMapping("/api/v1/candidates")
@Tag(name = "Candidates", description = "Operations for managing, searching, and filtering candidates")
public class CandidateController {

    private final CandidateService candidateService;

    public CandidateController(CandidateService candidateService) {
        this.candidateService = candidateService;
    }

    @PostMapping
    @Operation(summary = "Create a new candidate")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Candidate created"),
            @ApiResponse(responseCode = "400", description = "Invalid input payload"),
            @ApiResponse(responseCode = "409", description = "Duplicate email")
    })
    public ResponseEntity<CandidateResponse> createCandidate(@Valid @RequestBody CreateCandidateRequest request) {
        CandidateResponse created = candidateService.createCandidate(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location)
                .eTag(formatETag(created.version()))
                .body(created);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a candidate by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Candidate found"),
            @ApiResponse(responseCode = "400", description = "Invalid candidate ID format"),
            @ApiResponse(responseCode = "404", description = "Candidate not found")
    })
    public ResponseEntity<CandidateResponse> getCandidateById(@PathVariable UUID id) {
        CandidateResponse candidate = candidateService.getCandidateById(id);
        return ResponseEntity.ok()
                .eTag(formatETag(candidate.version()))
                .body(candidate);
    }

    @GetMapping
    @Operation(summary = "Search and filter candidates using multiple criteria with pagination and sorting")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Paginated candidates returned"),
            @ApiResponse(responseCode = "400", description = "Invalid filter or sort parameter")
    })
    public ResponseEntity<PagedResponse<CandidateResponse>> searchCandidates(
            @Parameter(description = "Keyword matched across name, email, title, company, location, summary, and skills")
            @RequestParam(name = "q", required = false) String query,

            @Parameter(description = "Filter by one or more pipeline statuses")
            @RequestParam(name = "status", required = false) Set<CandidateStatus> statuses,

            @Parameter(description = "Filter by one or more acquisition sources")
            @RequestParam(name = "source", required = false) Set<CandidateSource> sources,

            @Parameter(description = "Case-insensitive partial match on location")
            @RequestParam(required = false) String location,

            @Parameter(description = "Minimum years of experience (inclusive)")
            @RequestParam(required = false) Integer minExperience,

            @Parameter(description = "Maximum years of experience (inclusive)")
            @RequestParam(required = false) Integer maxExperience,

            @Parameter(description = "Minimum expected salary (inclusive)")
            @RequestParam(required = false) BigDecimal minExpectedSalary,

            @Parameter(description = "Maximum expected salary (inclusive)")
            @RequestParam(required = false) BigDecimal maxExpectedSalary,

            @Parameter(description = "3-letter ISO currency code filter")
            @RequestParam(required = false) String currency,

            @Parameter(description = "Candidates available on or before this ISO date (YYYY-MM-DD)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate availableFromBefore,

            @Parameter(description = "Filter by skills (comma-separated or repeated query parameters)")
            @RequestParam(required = false) List<String> skills,

            @Parameter(description = "Whether candidate must possess ALL or ANY listed skills")
            @RequestParam(defaultValue = "ALL") SkillMatchMode skillMatchMode,

            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        CandidateSearchFilter filter = new CandidateSearchFilter(
                query,
                statuses,
                sources,
                location,
                minExperience,
                maxExperience,
                minExpectedSalary,
                maxExpectedSalary,
                currency,
                availableFromBefore,
                skills,
                skillMatchMode
        );
        return ResponseEntity.ok(candidateService.searchCandidates(filter, pageable));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing candidate")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Candidate updated"),
            @ApiResponse(responseCode = "400", description = "Invalid input payload"),
            @ApiResponse(responseCode = "404", description = "Candidate not found"),
            @ApiResponse(responseCode = "409", description = "Duplicate email or optimistic lock conflict")
    })
    public ResponseEntity<CandidateResponse> updateCandidate(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateCandidateRequest request) {
        CandidateResponse updated = candidateService.updateCandidate(id, request);
        return ResponseEntity.ok()
                .eTag(formatETag(updated.version()))
                .body(updated);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Update only a candidate's pipeline status")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Candidate status updated"),
            @ApiResponse(responseCode = "400", description = "Invalid status payload"),
            @ApiResponse(responseCode = "404", description = "Candidate not found"),
            @ApiResponse(responseCode = "409", description = "Optimistic lock conflict")
    })
    public ResponseEntity<CandidateResponse> updateCandidateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody PatchCandidateStatusRequest request) {
        CandidateResponse updated = candidateService.updateCandidateStatus(id, request);
        return ResponseEntity.ok()
                .eTag(formatETag(updated.version()))
                .body(updated);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a candidate by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Candidate deleted"),
            @ApiResponse(responseCode = "404", description = "Candidate not found")
    })
    public ResponseEntity<Void> deleteCandidate(@PathVariable UUID id) {
        candidateService.deleteCandidate(id);
        return ResponseEntity.noContent().build();
    }

    private String formatETag(Long version) {
        return "\"" + (version != null ? version : 0L) + "\"";
    }
}
