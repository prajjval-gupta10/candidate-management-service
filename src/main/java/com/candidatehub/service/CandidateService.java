package com.candidatehub.service;

import com.candidatehub.dto.CandidateResponse;
import com.candidatehub.dto.CandidateSearchFilter;
import com.candidatehub.dto.CreateCandidateRequest;
import com.candidatehub.dto.PagedResponse;
import com.candidatehub.dto.PatchCandidateStatusRequest;
import com.candidatehub.dto.UpdateCandidateRequest;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

/**
 * Application service contract for managing and querying candidates.
 */
public interface CandidateService {

    CandidateResponse createCandidate(CreateCandidateRequest request);

    CandidateResponse getCandidateById(UUID id);

    PagedResponse<CandidateResponse> searchCandidates(CandidateSearchFilter filter, Pageable pageable);

    CandidateResponse updateCandidate(UUID id, UpdateCandidateRequest request);

    CandidateResponse updateCandidateStatus(UUID id, PatchCandidateStatusRequest request);

    void deleteCandidate(UUID id);
}
