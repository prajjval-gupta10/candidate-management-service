package com.candidatehub.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Normalized skill entry associated with a {@link Candidate}.
 */
@Entity
@Table(name = "candidate_skills")
public class CandidateSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id", nullable = false)
    private Candidate candidate;

    @Column(name = "skill_name", nullable = false, length = 80)
    private String skillName;

    @Column(name = "normalized_name", nullable = false, length = 80)
    private String normalizedName;

    protected CandidateSkill() {
        // Required by JPA
    }

    public CandidateSkill(Candidate candidate, String skillName) {
        this.candidate = Objects.requireNonNull(candidate, "candidate must not be null");
        assignSkillName(skillName);
    }

    public static String normalize(String rawSkill) {
        return rawSkill == null ? "" : rawSkill.trim().toLowerCase(Locale.ROOT);
    }

    void setCandidate(Candidate candidate) {
        this.candidate = candidate;
    }

    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        assignSkillName(skillName);
    }

    private void assignSkillName(String rawSkillName) {
        String trimmed = Objects.requireNonNull(rawSkillName, "skillName must not be null").trim();
        this.skillName = trimmed;
        this.normalizedName = normalize(trimmed);
    }

    public String getNormalizedName() {
        return normalizedName;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CandidateSkill other)) {
            return false;
        }
        return Objects.equals(normalizedName, other.normalizedName);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(normalizedName);
    }
}
