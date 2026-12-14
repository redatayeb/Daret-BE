package org.exemple.daretbe.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.exemple.daretbe.entity.Round;
import org.exemple.daretbe.entity.RoundStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoundRepository extends JpaRepository<Round, Long> {

    @EntityGraph(attributePaths = {"beneficiaryMembership", "beneficiaryMembership.user"})
    List<Round> findAllByGroupIdOrderByRoundNumberAsc(Long groupId);

    @EntityGraph(attributePaths = {"beneficiaryMembership", "beneficiaryMembership.user"})
    Optional<Round> findFirstByGroupIdAndStatusOrderByRoundNumberAsc(Long groupId, RoundStatus status);

    Optional<Round> findByGroupIdAndRoundNumber(Long groupId, Integer roundNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Round r JOIN FETCH r.group WHERE r.id = :id")
    Optional<Round> findByIdForUpdate(@Param("id") Long id);
}
