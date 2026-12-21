package com.candidatehub.service;

import com.candidatehub.domain.Candidate;
import com.candidatehub.dto.CandidateResponse;
import com.candidatehub.dto.CandidateSearchFilter;
import com.candidatehub.dto.CreateCandidateRequest;
import com.candidatehub.dto.PagedResponse;
import com.candidatehub.dto.PatchCandidateStatusRequest;
import com.candidatehub.dto.UpdateCandidateRequest;
import com.candidatehub.exception.DuplicateResourceException;
import com.candidatehub.exception.InvalidFilterException;
import com.candidatehub.exception.OptimisticLockConflictException;
import com.candidatehub.exception.ResourceNotFoundException;
import com.candidatehub.mapper.CandidateMapper;
import com.candidatehub.repository.CandidateRepository;
import com.candidatehub.repository.CandidateSpecifications;
import com.candidatehub.util.PiiMasker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Transactional implementation of {@link CandidateService}.
 */
@Service
public class CandidateServiceImpl implements CandidateService {

    private static final Logger log = LoggerFactory.getLogger(CandidateServiceImpl.class);
    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt",
            "updatedAt",
            "firstName",
            "lastName",
            "email",
            "yearsOfExperience",
            "expectedSalary",
            "status",
            "availableFrom"
    );

    private final CandidateRepository candidateRepository;
    private final CandidateMapper candidateMapper;

    public CandidateServiceImpl(CandidateRepository candidateRepository, CandidateMapper candidateMapper) {
        this.candidateRepository = candidateRepository;
        this.candidateMapper = candidateMapper;
    }

    @Override
    @Transactional
    public CandidateResponse createCandidate(CreateCandidateRequest request) {
        String normalizedEmail = candidateMapper.normalizeEmail(request.email());
        if (candidateRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException("A candidate with email '" + normalizedEmail + "' already exists");
        }

        Candidate candidate = candidateMapper.toEntity(request);
        Candidate saved = saveWithUniqueEmailGuard(candidate, normalizedEmail);
        log.info("Created candidate id={} email={} status={}",
                saved.getId(), PiiMasker.maskEmail(saved.getEmail()), saved.getStatus());
        return candidateMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateResponse getCandidateById(UUID id) {
        Candidate candidate = findCandidateOrThrow(id);
        return candidateMapper.toResponse(candidate);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<CandidateResponse> searchCandidates(CandidateSearchFilter filter, Pageable pageable) {
        validateFilter(filter);
        validatePageable(pageable);

        Specification<Candidate> specification = CandidateSpecifications.fromFilter(filter);
        Page<Candidate> page = candidateRepository.findAll(specification, pageable);

        if (!page.hasContent()) {
            return PagedResponse.of(page, List.of());
        }

        // Two-step fetch avoids N+1 queries and avoids Hibernate in-memory pagination warnings.
        List<UUID> orderedIds = page.getContent().stream()
                .map(Candidate::getId)
                .toList();
        Map<UUID, Candidate> hydratedById = candidateRepository.findAllWithSkillsByIdIn(orderedIds).stream()
                .collect(Collectors.toMap(Candidate::getId, Function.identity()));

        List<CandidateResponse> responses = orderedIds.stream()
                .map(hydratedById::get)
                .map(candidateMapper::toResponse)
                .toList();

        return PagedResponse.of(page, responses);
    }

    @Override
    @Transactional
    public CandidateResponse updateCandidate(UUID id, UpdateCandidateRequest request) {
        Candidate candidate = findCandidateOrThrow(id);
        verifyOptimisticVersion(candidate, request.version());

        String normalizedEmail = candidateMapper.normalizeEmail(request.email());
        if (candidateRepository.existsByEmailAndIdNot(normalizedEmail, id)) {
            throw new DuplicateResourceException("A candidate with email '" + normalizedEmail + "' already exists");
        }

        candidateMapper.updateEntity(candidate, request);
        Candidate saved = saveWithUniqueEmailGuard(candidate, normalizedEmail);
        log.info("Updated candidate id={} email={} version={}",
                saved.getId(), PiiMasker.maskEmail(saved.getEmail()), saved.getVersion());
        return candidateMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public CandidateResponse updateCandidateStatus(UUID id, PatchCandidateStatusRequest request) {
        Candidate candidate = findCandidateOrThrow(id);
        verifyOptimisticVersion(candidate, request.version());

        candidate.setStatus(request.status());
        Candidate saved = candidateRepository.saveAndFlush(candidate);
        log.info("Updated candidate status id={} status={} version={}",
                saved.getId(), saved.getStatus(), saved.getVersion());
        return candidateMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public void deleteCandidate(UUID id) {
        Candidate candidate = findCandidateOrThrow(id);
        candidateRepository.delete(candidate);
        log.info("Deleted candidate id={} email={}", id, PiiMasker.maskEmail(candidate.getEmail()));
    }

    private Candidate findCandidateOrThrow(UUID id) {
        return candidateRepository.findWithSkillsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found with id: " + id));
    }

    private Candidate saveWithUniqueEmailGuard(Candidate candidate, String normalizedEmail) {
        try {
            return candidateRepository.saveAndFlush(candidate);
        } catch (DataIntegrityViolationException ex) {
            String message = ex.getMostSpecificCause().getMessage();
            if (message != null && message.toLowerCase(java.util.Locale.ROOT).contains("uk_candidates_email")) {
                throw new DuplicateResourceException("A candidate with email '" + normalizedEmail + "' already exists");
            }
            throw ex;
        }
    }

    private void verifyOptimisticVersion(Candidate candidate, Long expectedVersion) {
        if (expectedVersion != null && !Objects.equals(candidate.getVersion(), expectedVersion)) {
            throw new OptimisticLockConflictException(
                    "Candidate " + candidate.getId() + " was modified concurrently. Expected version "
                            + expectedVersion + ", actual version " + candidate.getVersion());
        }
    }

    private void validateFilter(CandidateSearchFilter filter) {
        if (filter == null) {
            return;
        }
        if (filter.minExperience() != null && filter.minExperience() < 0) {
            throw new InvalidFilterException("minExperience must be greater than or equal to 0");
        }
        if (filter.maxExperience() != null && filter.maxExperience() < 0) {
            throw new InvalidFilterException("maxExperience must be greater than or equal to 0");
        }
        if (filter.minExperience() != null && filter.maxExperience() != null
                && filter.minExperience() > filter.maxExperience()) {
            throw new InvalidFilterException("minExperience must be less than or equal to maxExperience");
        }
        if (filter.minExpectedSalary() != null && filter.minExpectedSalary().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidFilterException("minExpectedSalary must be greater than or equal to 0");
        }
        if (filter.maxExpectedSalary() != null && filter.maxExpectedSalary().compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidFilterException("maxExpectedSalary must be greater than or equal to 0");
        }
        if (filter.minExpectedSalary() != null && filter.maxExpectedSalary() != null
                && filter.minExpectedSalary().compareTo(filter.maxExpectedSalary()) > 0) {
            throw new InvalidFilterException("minExpectedSalary must be less than or equal to maxExpectedSalary");
        }
        if (filter.currency() != null && !filter.currency().isBlank() && !filter.currency().trim().matches("^[A-Za-z]{3}$")) {
            throw new InvalidFilterException("currency must be a 3-letter ISO 4217 code");
        }
    }

    private void validatePageable(Pageable pageable) {
        if (pageable.getPageSize() < 1 || pageable.getPageSize() > MAX_PAGE_SIZE) {
            throw new InvalidFilterException("Page size must be between 1 and " + MAX_PAGE_SIZE);
        }
        for (Sort.Order order : pageable.getSort()) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new InvalidFilterException(
                        "Unsupported sort field '" + order.getProperty()
                                + "'. Allowed fields: " + ALLOWED_SORT_FIELDS);
            }
        }
    }
}
