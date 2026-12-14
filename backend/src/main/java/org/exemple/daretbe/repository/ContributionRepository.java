package org.exemple.daretbe.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.exemple.daretbe.entity.Contribution;
import org.exemple.daretbe.entity.ContributionStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContributionRepository extends JpaRepository<Contribution, Long> {

    List<Contribution> findAllByRoundId(Long roundId);

    @EntityGraph(attributePaths = {"membership", "membership.user", "round"})
    List<Contribution> findAllWithMemberByRoundIdOrderByMembershipPayoutOrderAsc(Long roundId);

    @EntityGraph(attributePaths = {"round", "round.group", "membership", "membership.user"})
    Optional<Contribution> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"round", "membership", "membership.user"})
    List<Contribution> findAllByRoundGroupIdAndMembershipUserIdOrderByRoundRoundNumberAsc(
            Long groupId, Long userId);

    boolean existsByRoundIdAndStatusNot(Long roundId, ContributionStatus status);

    @EntityGraph(attributePaths = {"round", "round.group", "membership", "membership.user"})
    @Query("""
            SELECT c FROM Contribution c
            WHERE c.round.status = org.exemple.daretbe.entity.RoundStatus.CURRENT
              AND c.status = org.exemple.daretbe.entity.ContributionStatus.PENDING
              AND c.round.dueDate = :dueDate
            """)
    List<Contribution> findPendingInCurrentRoundsByDueDate(@Param("dueDate") LocalDate dueDate);

    @EntityGraph(attributePaths = {"round", "round.group", "membership", "membership.user"})
    @Query("""
            SELECT c FROM Contribution c
            WHERE c.round.status = org.exemple.daretbe.entity.RoundStatus.CURRENT
              AND c.status <> org.exemple.daretbe.entity.ContributionStatus.CONFIRMED
              AND c.round.dueDate < :today
            """)
    List<Contribution> findOverdueInCurrentRounds(@Param("today") LocalDate today);
}
