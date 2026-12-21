package com.candidatehub.service;

import com.candidatehub.domain.Candidate;
import com.candidatehub.domain.CandidateSource;
import com.candidatehub.domain.CandidateStatus;
import com.candidatehub.dto.CandidateResponse;
import com.candidatehub.dto.CandidateSearchFilter;
import com.candidatehub.dto.CreateCandidateRequest;
import com.candidatehub.dto.PagedResponse;
import com.candidatehub.dto.PatchCandidateStatusRequest;
import com.candidatehub.dto.SkillMatchMode;
import com.candidatehub.dto.UpdateCandidateRequest;
import com.candidatehub.exception.DuplicateResourceException;
import com.candidatehub.exception.InvalidFilterException;
import com.candidatehub.exception.OptimisticLockConflictException;
import com.candidatehub.exception.ResourceNotFoundException;
import com.candidatehub.mapper.CandidateMapper;
import com.candidatehub.repository.CandidateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CandidateServiceImplTest {

    @Mock
    private CandidateRepository candidateRepository;

    private CandidateMapper candidateMapper;
    private CandidateServiceImpl candidateService;

    @BeforeEach
    void setUp() {
        candidateMapper = new CandidateMapper();
        candidateService = new CandidateServiceImpl(candidateRepository, candidateMapper);
    }

    @Test
    void createCandidate_throwsDuplicateWhenEmailExists() {
        CreateCandidateRequest request = sampleCreateRequest("Alice@Example.com");
        when(candidateRepository.existsByEmail("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> candidateService.createCandidate(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("alice@example.com");
    }

    @Test
    void createCandidate_translatesDataIntegrityViolationToDuplicate() {
        CreateCandidateRequest request = sampleCreateRequest("race@example.com");
        when(candidateRepository.existsByEmail("race@example.com")).thenReturn(false);
        when(candidateRepository.saveAndFlush(any(Candidate.class)))
                .thenThrow(new DataIntegrityViolationException("uk_candidates_email"));

        assertThatThrownBy(() -> candidateService.createCandidate(request))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void getCandidateById_throwsNotFoundWhenMissing() {
        UUID id = UUID.randomUUID();
        when(candidateRepository.findWithSkillsById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> candidateService.getCandidateById(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateCandidate_throwsOptimisticLockConflictWhenVersionDiffers() {
        UUID id = UUID.randomUUID();
        Candidate existing = candidateWithId(id, 3L, "old@example.com");
        when(candidateRepository.findWithSkillsById(id)).thenReturn(Optional.of(existing));

        UpdateCandidateRequest request = new UpdateCandidateRequest(
                "Alice", "Smith", "old@example.com", null, null, null, null,
                5, null, null, null, null, CandidateStatus.SCREENING, CandidateSource.LINKEDIN,
                null, null, null, List.of("Java"), 2L
        );

        assertThatThrownBy(() -> candidateService.updateCandidate(id, request))
                .isInstanceOf(OptimisticLockConflictException.class);
    }

    @Test
    void updateCandidateStatus_updatesStatusWhenVersionMatches() {
        UUID id = UUID.randomUUID();
        Candidate existing = candidateWithId(id, 1L, "alice@example.com");
        when(candidateRepository.findWithSkillsById(id)).thenReturn(Optional.of(existing));
        when(candidateRepository.saveAndFlush(existing)).thenReturn(existing);

        CandidateResponse response = candidateService.updateCandidateStatus(
                id, new PatchCandidateStatusRequest(CandidateStatus.OFFERED, 1L));

        assertThat(response.status()).isEqualTo(CandidateStatus.OFFERED);
        verify(candidateRepository).saveAndFlush(existing);
    }

    @Test
    void updateCandidate_throwsDuplicateWhenEmailBelongsToAnotherCandidate() {
        UUID id = UUID.randomUUID();
        Candidate existing = candidateWithId(id, 0L, "old@example.com");
        when(candidateRepository.findWithSkillsById(id)).thenReturn(Optional.of(existing));
        when(candidateRepository.existsByEmailAndIdNot("taken@example.com", id)).thenReturn(true);

        UpdateCandidateRequest request = new UpdateCandidateRequest(
                "Alice", "Smith", "taken@example.com", null, null, null, null,
                5, null, null, null, null, CandidateStatus.SCREENING, CandidateSource.LINKEDIN,
                null, null, null, List.of("Java"), 0L
        );

        assertThatThrownBy(() -> candidateService.updateCandidate(id, request))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void deleteCandidate_deletesExistingAndThrowsWhenMissing() {
        UUID id = UUID.randomUUID();
        Candidate existing = candidateWithId(id, 0L, "alice@example.com");
        when(candidateRepository.findWithSkillsById(id)).thenReturn(Optional.of(existing));

        candidateService.deleteCandidate(id);
        verify(candidateRepository).delete(existing);

        UUID missingId = UUID.randomUUID();
        when(candidateRepository.findWithSkillsById(missingId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> candidateService.deleteCandidate(missingId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void searchCandidates_preservesPageOrderDuringTwoStepHydration() {
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        Candidate first = candidateWithId(firstId, 0L, "first@example.com");
        Candidate second = candidateWithId(secondId, 0L, "second@example.com");

        Pageable pageable = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createdAt"));
        when(candidateRepository.findAll(org.mockito.ArgumentMatchers.<Specification<Candidate>>any(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(first, second), pageable, 2));
        // Return in reversed order from IN(...) query to verify page order preservation
        when(candidateRepository.findAllWithSkillsByIdIn(List.of(firstId, secondId)))
                .thenReturn(List.of(second, first));

        PagedResponse<CandidateResponse> result = candidateService.searchCandidates(emptyFilter(), pageable);

        assertThat(result.content())
                .extracting(CandidateResponse::id)
                .containsExactly(firstId, secondId);
    }

    @Test
    void searchCandidates_rejectsInvalidExperienceSalaryCurrencyAndSort() {
        Pageable validPageable = PageRequest.of(0, 20, Sort.by("createdAt"));

        assertThatThrownBy(() -> candidateService.searchCandidates(
                new CandidateSearchFilter(null, null, null, null, 10, 5, null, null, null, null, null, SkillMatchMode.ALL),
                validPageable))
                .isInstanceOf(InvalidFilterException.class);

        assertThatThrownBy(() -> candidateService.searchCandidates(
                new CandidateSearchFilter(null, null, null, null, null, null,
                        new BigDecimal("1000"), new BigDecimal("500"), null, null, null, SkillMatchMode.ALL),
                validPageable))
                .isInstanceOf(InvalidFilterException.class);

        assertThatThrownBy(() -> candidateService.searchCandidates(
                new CandidateSearchFilter(null, null, null, null, null, null, null, null, "US", null, null, SkillMatchMode.ALL),
                validPageable))
                .isInstanceOf(InvalidFilterException.class);

        Pageable badSort = PageRequest.of(0, 20, Sort.by("unknownField"));
        assertThatThrownBy(() -> candidateService.searchCandidates(emptyFilter(), badSort))
                .isInstanceOf(InvalidFilterException.class);

        Pageable oversized = PageRequest.of(0, 101);
        assertThatThrownBy(() -> candidateService.searchCandidates(emptyFilter(), oversized))
                .isInstanceOf(InvalidFilterException.class);
    }

    private CreateCandidateRequest sampleCreateRequest(String email) {
        return new CreateCandidateRequest(
                "Alice", "Smith", email, null, "Bengaluru", "Senior Java Dev", "Tech",
                5, null, null, null, null, CandidateStatus.NEW, CandidateSource.LINKEDIN,
                null, null, null, List.of("Java")
        );
    }

    private Candidate candidateWithId(UUID id, Long version, String email) {
        Candidate candidate = candidateMapper.toEntity(sampleCreateRequest(email));
        ReflectionTestUtils.setField(candidate, "id", id);
        ReflectionTestUtils.setField(candidate, "version", version);
        return candidate;
    }

    private CandidateSearchFilter emptyFilter() {
        return new CandidateSearchFilter(
                null, null, null, null, null, null, null, null, null, null, null, SkillMatchMode.ALL);
    }
}
