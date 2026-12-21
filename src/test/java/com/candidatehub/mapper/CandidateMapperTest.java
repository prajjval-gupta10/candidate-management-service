package com.candidatehub.mapper;

import com.candidatehub.domain.Candidate;
import com.candidatehub.domain.CandidateSkill;
import com.candidatehub.domain.CandidateSource;
import com.candidatehub.domain.CandidateStatus;
import com.candidatehub.dto.CandidateResponse;
import com.candidatehub.dto.CreateCandidateRequest;
import com.candidatehub.dto.UpdateCandidateRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CandidateMapperTest {

    private CandidateMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new CandidateMapper();
    }

    @Test
    void toEntity_normalizesFieldsDefaultsStatusAndDeduplicatesSkills() {
        CreateCandidateRequest request = new CreateCandidateRequest(
                "  Alice ",
                " Smith  ",
                "  Alice.Smith@Example.COM ",
                "   ",
                " Bengaluru, India ",
                " Senior Engineer ",
                " Acme Corp ",
                6,
                new BigDecimal("150000.00"),
                " usd ",
                30,
                LocalDate.of(2026, 5, 1),
                null,
                CandidateSource.LINKEDIN,
                "   ",
                " https://example.com/cv.pdf ",
                " Backend specialist ",
                List.of("Java", "java", " Spring Boot ", "PostgreSQL")
        );

        Candidate entity = mapper.toEntity(request);

        assertThat(entity.getFirstName()).isEqualTo("Alice");
        assertThat(entity.getLastName()).isEqualTo("Smith");
        assertThat(entity.getEmail()).isEqualTo("alice.smith@example.com");
        assertThat(entity.getPhone()).isNull();
        assertThat(entity.getLinkedinUrl()).isNull();
        assertThat(entity.getResumeUrl()).isEqualTo("https://example.com/cv.pdf");
        assertThat(entity.getCurrency()).isEqualTo("USD");
        assertThat(entity.getStatus()).isEqualTo(CandidateStatus.NEW);
        assertThat(entity.getSkills())
                .extracting(CandidateSkill::getSkillName)
                .containsExactly("Java", "Spring Boot", "PostgreSQL");
    }

    @Test
    void updateEntity_reconcilesSkillsWithoutDroppingUnchangedNormalizedEntries() {
        Candidate entity = mapper.toEntity(new CreateCandidateRequest(
                "Bob", "Jones", "bob@example.com", null, null, null, null,
                4, null, null, null, null, CandidateStatus.NEW, CandidateSource.DIRECT,
                null, null, null, List.of("Java", "Docker", "Redis")
        ));

        CandidateSkill originalJava = entity.getSkills().stream()
                .filter(s -> s.getNormalizedName().equals("java"))
                .findFirst()
                .orElseThrow();

        UpdateCandidateRequest update = new UpdateCandidateRequest(
                "Bob", "Jones", "BOB@example.com", "+1-555-1234",
                "Austin", "Staff Engineer", "TechCo", 5,
                new BigDecimal("160000.00"), "usd", 15, LocalDate.of(2026, 6, 1),
                CandidateStatus.INTERVIEWING, CandidateSource.REFERRAL,
                null, null, "Updated summary",
                List.of("JAVA", "Kubernetes"),
                0L
        );

        mapper.updateEntity(entity, update);
        CandidateResponse response = mapper.toResponse(entity);

        assertThat(response.fullName()).isEqualTo("Bob Jones");
        assertThat(response.email()).isEqualTo("bob@example.com");
        assertThat(response.status()).isEqualTo(CandidateStatus.INTERVIEWING);
        assertThat(response.skills()).containsExactly("JAVA", "Kubernetes");
        assertThat(entity.getSkills()).anyMatch(s -> s == originalJava && s.getSkillName().equals("JAVA"));
    }
}
