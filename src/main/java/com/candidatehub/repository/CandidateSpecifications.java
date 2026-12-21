package com.candidatehub.repository;

import com.candidatehub.domain.Candidate;
import com.candidatehub.domain.CandidateSkill;
import com.candidatehub.dto.CandidateSearchFilter;
import com.candidatehub.dto.SkillMatchMode;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Builds composable, SQL-injection-safe JPA {@link Specification} predicates
 * for keyword search and multi-criteria candidate filtering.
 */
public final class CandidateSpecifications {

    private static final char LIKE_ESCAPE_CHAR = '\\';

    private CandidateSpecifications() {
    }

    public static Specification<Candidate> fromFilter(CandidateSearchFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (filter.query() != null && !filter.query().isBlank()) {
                predicates.add(buildKeywordPredicate(filter.query().trim(), root, query, cb));
            }

            if (filter.statuses() != null && !filter.statuses().isEmpty()) {
                predicates.add(root.get("status").in(filter.statuses()));
            }

            if (filter.sources() != null && !filter.sources().isEmpty()) {
                predicates.add(root.get("source").in(filter.sources()));
            }

            if (filter.location() != null && !filter.location().isBlank()) {
                String pattern = containsPattern(filter.location().trim());
                predicates.add(cb.like(cb.lower(root.get("location")), pattern, LIKE_ESCAPE_CHAR));
            }

            if (filter.minExperience() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("yearsOfExperience"), filter.minExperience()));
            }

            if (filter.maxExperience() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("yearsOfExperience"), filter.maxExperience()));
            }

            if (filter.minExpectedSalary() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("expectedSalary"), filter.minExpectedSalary()));
            }

            if (filter.maxExpectedSalary() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("expectedSalary"), filter.maxExpectedSalary()));
            }

            if (filter.currency() != null && !filter.currency().isBlank()) {
                predicates.add(cb.equal(root.get("currency"), filter.currency().trim().toUpperCase(Locale.ROOT)));
            }

            if (filter.availableFromBefore() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("availableFrom"), filter.availableFromBefore()));
            }

            Set<String> normalizedSkills = normalizeSkills(filter.skills());
            if (!normalizedSkills.isEmpty()) {
                SkillMatchMode mode = filter.effectiveSkillMatchMode();
                if (mode == SkillMatchMode.ANY) {
                    predicates.add(existsAnySkill(normalizedSkills, root, query, cb));
                } else {
                    for (String skill : normalizedSkills) {
                        predicates.add(existsExactSkill(skill, root, query, cb));
                    }
                }
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Predicate buildKeywordPredicate(
            String rawKeyword,
            Root<Candidate> root,
            CriteriaQuery<?> query,
            CriteriaBuilder cb) {

        String pattern = containsPattern(rawKeyword);
        Expression<String> fullName = cb.concat(
                cb.concat(cb.lower(root.get("firstName")), " "),
                cb.lower(root.get("lastName"))
        );

        Subquery<Integer> skillSubquery = query.subquery(Integer.class);
        Root<CandidateSkill> skillRoot = skillSubquery.from(CandidateSkill.class);
        skillSubquery.select(cb.literal(1)).where(
                cb.equal(skillRoot.get("candidate"), root),
                cb.like(skillRoot.get("normalizedName"), pattern, LIKE_ESCAPE_CHAR)
        );

        return cb.or(
                cb.like(cb.lower(root.get("firstName")), pattern, LIKE_ESCAPE_CHAR),
                cb.like(cb.lower(root.get("lastName")), pattern, LIKE_ESCAPE_CHAR),
                cb.like(fullName, pattern, LIKE_ESCAPE_CHAR),
                cb.like(cb.lower(root.get("email")), pattern, LIKE_ESCAPE_CHAR),
                cb.like(cb.lower(root.get("currentTitle")), pattern, LIKE_ESCAPE_CHAR),
                cb.like(cb.lower(root.get("currentCompany")), pattern, LIKE_ESCAPE_CHAR),
                cb.like(cb.lower(root.get("location")), pattern, LIKE_ESCAPE_CHAR),
                cb.like(cb.lower(root.get("summary")), pattern, LIKE_ESCAPE_CHAR),
                cb.exists(skillSubquery)
        );
    }

    private static Predicate existsAnySkill(
            Set<String> normalizedSkills,
            Root<Candidate> root,
            CriteriaQuery<?> query,
            CriteriaBuilder cb) {

        Subquery<Integer> subquery = query.subquery(Integer.class);
        Root<CandidateSkill> skillRoot = subquery.from(CandidateSkill.class);
        subquery.select(cb.literal(1)).where(
                cb.equal(skillRoot.get("candidate"), root),
                skillRoot.get("normalizedName").in(normalizedSkills)
        );
        return cb.exists(subquery);
    }

    private static Predicate existsExactSkill(
            String normalizedSkill,
            Root<Candidate> root,
            CriteriaQuery<?> query,
            CriteriaBuilder cb) {

        Subquery<Integer> subquery = query.subquery(Integer.class);
        Root<CandidateSkill> skillRoot = subquery.from(CandidateSkill.class);
        subquery.select(cb.literal(1)).where(
                cb.equal(skillRoot.get("candidate"), root),
                cb.equal(skillRoot.get("normalizedName"), normalizedSkill)
        );
        return cb.exists(subquery);
    }

    private static Set<String> normalizeSkills(List<String> rawSkills) {
        Set<String> normalized = new LinkedHashSet<>();
        if (rawSkills == null) {
            return normalized;
        }
        for (String skill : rawSkills) {
            if (skill != null && !skill.isBlank()) {
                normalized.add(CandidateSkill.normalize(skill));
            }
        }
        return normalized;
    }

    private static String containsPattern(String raw) {
        String lower = raw.toLowerCase(Locale.ROOT);
        StringBuilder escaped = new StringBuilder(lower.length() + 4);
        escaped.append('%');
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (c == LIKE_ESCAPE_CHAR || c == '%' || c == '_') {
                escaped.append(LIKE_ESCAPE_CHAR);
            }
            escaped.append(c);
        }
        escaped.append('%');
        return escaped.toString();
    }
}
