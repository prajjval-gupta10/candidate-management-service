package com.candidatehub.repository;

import com.candidatehub.config.JpaAuditingConfig;
import com.candidatehub.domain.Candidate;
import com.candidatehub.domain.CandidateSource;
import com.candidatehub.domain.CandidateStatus;
import com.candidatehub.dto.CandidateSearchFilter;
import com.candidatehub.dto.SkillMatchMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@Import(JpaAuditingConfig.class)
class CandidateRepositoryTest {

    @Autowired
    private CandidateRepository candidateRepository;

    @Autowired
    private TestEntityManager entityManager;

    @BeforeEach
    void setUp() {
        candidateRepository.deleteAll();

        Candidate alice = buildCandidate(
                "Alice", "Smith", "alice@example.com", "Bengaluru, India",
                "Senior Backend Engineer", "FinCore", 7, new BigDecimal("140000.00"), "USD",
                LocalDate.of(2026, 4, 15), CandidateStatus.INTERVIEWING, CandidateSource.LINKEDIN,
                "Expert in Java 21, Spring Boot, and distributed messaging.",
                List.of("Java", "Spring Boot", "Kafka")
        );

        Candidate bob = buildCandidate(
                "Bob", "Johnson", "bob@example.com", "London, UK",
                "Frontend Architect", "WebFlow", 9, new BigDecimal("110000.00"), "GBP",
                LocalDate.of(2026, 5, 20), CandidateStatus.SCREENING, CandidateSource.REFERRAL,
                "Builds accessible design systems and 100% tested UI libraries.",
                List.of("TypeScript", "React", "Java")
        );

        Candidate carol = buildCandidate(
                "Carol", "White", "carol@example.com", "Berlin, Germany",
                "DevOps Engineer", "CloudOps", 4, new BigDecimal("95000.00"), "EUR",
                LocalDate.of(2026, 3, 10), CandidateStatus.NEW, CandidateSource.CAREER_PORTAL,
                "Kubernetes and Terraform automation specialist.",
                List.of("Kubernetes", "Terraform", "AWS")
        );

        candidateRepository.saveAllAndFlush(List.of(alice, bob, carol));
    }

    @Test
    void searchByKeyword_matchesFullNameSkillsAndEscapesLikeWildcards() {
        Page<Candidate> fullNameMatch = candidateRepository.findAll(
                CandidateSpecifications.fromFilter(filterWithQuery("alice smith")),
                PageRequest.of(0, 10));
        assertThat(fullNameMatch.getContent())
                .extracting(Candidate::getEmail)
                .containsExactly("alice@example.com");

        Page<Candidate> skillMatch = candidateRepository.findAll(
                CandidateSpecifications.fromFilter(filterWithQuery("terraform")),
                PageRequest.of(0, 10));
        assertThat(skillMatch.getContent())
                .extracting(Candidate::getEmail)
                .containsExactly("carol@example.com");

        // '%' must be treated as literal character, not wildcard matching all candidates
        Page<Candidate> literalPercentMatch = candidateRepository.findAll(
                CandidateSpecifications.fromFilter(filterWithQuery("100%")),
                PageRequest.of(0, 10));
        assertThat(literalPercentMatch.getContent())
                .extracting(Candidate::getEmail)
                .containsExactly("bob@example.com");
    }

    @Test
    void filterBySkills_supportsAllAndAnyModesWithoutDuplicates() {
        CandidateSearchFilter allSkills = new CandidateSearchFilter(
                null, null, null, null, null, null, null, null, null, null,
                List.of("java", "kafka"), SkillMatchMode.ALL);
        Page<Candidate> allResult = candidateRepository.findAll(
                CandidateSpecifications.fromFilter(allSkills), PageRequest.of(0, 10));
        assertThat(allResult.getContent())
                .extracting(Candidate::getEmail)
                .containsExactly("alice@example.com");

        CandidateSearchFilter anySkills = new CandidateSearchFilter(
                null, null, null, null, null, null, null, null, null, null,
                List.of("kafka", "react"), SkillMatchMode.ANY);
        Page<Candidate> anyResult = candidateRepository.findAll(
                CandidateSpecifications.fromFilter(anySkills),
                PageRequest.of(0, 10, Sort.by("firstName")));
        assertThat(anyResult.getContent())
                .extracting(Candidate::getEmail)
                .containsExactly("alice@example.com", "bob@example.com");
    }

    @Test
    void multiCriteriaFilter_combinesStatusExperienceLocationSalaryAndAvailability() {
        CandidateSearchFilter combined = new CandidateSearchFilter(
                null,
                Set.of(CandidateStatus.INTERVIEWING, CandidateStatus.SCREENING),
                Set.of(CandidateSource.LINKEDIN, CandidateSource.REFERRAL),
                "india",
                5,
                10,
                new BigDecimal("100000"),
                new BigDecimal("150000"),
                "usd",
                LocalDate.of(2026, 4, 30),
                List.of("Java", "Spring Boot"),
                SkillMatchMode.ALL
        );

        Page<Candidate> result = candidateRepository.findAll(
                CandidateSpecifications.fromFilter(combined), PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().getFirst().getEmail()).isEqualTo("alice@example.com");
    }

    @Test
    void replaceSkills_persistsSkillUpdatesWithoutUniqueConstraintError() {
        Candidate alice = candidateRepository.findAll().stream()
                .filter(c -> c.getEmail().equals("alice@example.com"))
                .findFirst()
                .orElseThrow();

        alice.replaceSkills(List.of("JAVA", "Spring Boot", "PostgreSQL"));
        candidateRepository.saveAndFlush(alice);
        entityManager.clear();

        Candidate reloaded = candidateRepository.findWithSkillsById(alice.getId()).orElseThrow();
        assertThat(reloaded.getSkills())
                .extracting(s -> s.getSkillName())
                .containsExactly("JAVA", "PostgreSQL", "Spring Boot");
    }

    private CandidateSearchFilter filterWithQuery(String query) {
        return new CandidateSearchFilter(
                query, null, null, null, null, null, null, null, null, null, null, SkillMatchMode.ALL);
    }

    private Candidate buildCandidate(
            String firstName,
            String lastName,
            String email,
            String location,
            String title,
            String company,
            int experience,
            BigDecimal salary,
            String currency,
            LocalDate availableFrom,
            CandidateStatus status,
            CandidateSource source,
            String summary,
            List<String> skills) {

        Candidate candidate = new Candidate();
        candidate.setFirstName(firstName);
        candidate.setLastName(lastName);
        candidate.setEmail(email);
        candidate.setLocation(location);
        candidate.setCurrentTitle(title);
        candidate.setCurrentCompany(company);
        candidate.setYearsOfExperience(experience);
        candidate.setExpectedSalary(salary);
        candidate.setCurrency(currency);
        candidate.setAvailableFrom(availableFrom);
        candidate.setStatus(status);
        candidate.setSource(source);
        candidate.setSummary(summary);
        candidate.replaceSkills(skills);
        return candidate;
    }
}
