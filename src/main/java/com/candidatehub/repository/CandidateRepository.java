package com.candidatehub.repository;

import com.candidatehub.domain.Candidate;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for {@link Candidate} entities.
 */
public interface CandidateRepository extends JpaRepository<Candidate, UUID>, JpaSpecificationExecutor<Candidate> {

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, UUID id);

    @EntityGraph(attributePaths = "skills")
    Optional<Candidate> findWithSkillsById(UUID id);

    @EntityGraph(attributePaths = "skills")
    @Query("SELECT c FROM Candidate c WHERE c.id IN :ids")
    List<Candidate> findAllWithSkillsByIdIn(@Param("ids") Collection<UUID> ids);
}
