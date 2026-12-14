package org.exemple.daretbe.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.exemple.daretbe.entity.Membership;
import org.exemple.daretbe.repository.projection.GroupSummaryProjection;
import org.exemple.daretbe.repository.projection.NextPaymentProjection;
import org.exemple.daretbe.repository.projection.NextPayoutProjection;
import org.exemple.daretbe.repository.projection.TransactionProjection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface DashboardRepository extends Repository<Membership, Long> {

    @Query("""
            SELECT COALESCE(SUM(c.amount), 0)
            FROM Contribution c
            WHERE c.membership.user.id = :userId
              AND c.status = org.exemple.daretbe.entity.ContributionStatus.CONFIRMED
            """)
    BigDecimal sumConfirmedByUserId(@Param("userId") Long userId);

    @Query("""
            SELECT COALESCE(SUM(c.amount), 0)
            FROM Contribution c
            WHERE c.membership.user.id = :userId
              AND c.status = org.exemple.daretbe.entity.ContributionStatus.CONFIRMED
              AND COALESCE(c.confirmedAt, c.paidAt, c.updatedAt) >= :startInclusive
              AND COALESCE(c.confirmedAt, c.paidAt, c.updatedAt) < :endExclusive
            """)
    BigDecimal sumConfirmedBetween(
            @Param("userId") Long userId,
            @Param("startInclusive") Instant startInclusive,
            @Param("endExclusive") Instant endExclusive);

    @Query("""
            SELECT COALESCE(SUM(c.amount), 0)
            FROM Contribution c
            WHERE c.membership.user.id = :userId
              AND c.round.group.status <> org.exemple.daretbe.entity.GroupStatus.DRAFT
            """)
    BigDecimal sumExpectedInNonDraftGroups(@Param("userId") Long userId);

    @Query("""
            SELECT new org.exemple.daretbe.repository.projection.NextPaymentProjection(
                g.id, g.name, r.roundNumber, r.dueDate, c.amount
            )
            FROM Contribution c
            JOIN c.round r
            JOIN r.group g
            WHERE c.membership.user.id = :userId
              AND r.status = org.exemple.daretbe.entity.RoundStatus.CURRENT
              AND c.status <> org.exemple.daretbe.entity.ContributionStatus.CONFIRMED
            ORDER BY r.dueDate ASC
            """)
    List<NextPaymentProjection> findEarliestPendingPayments(
            @Param("userId") Long userId, Pageable pageable);

    @Query("""
            SELECT new org.exemple.daretbe.repository.projection.NextPayoutProjection(
                g.id, g.name, r.roundNumber, r.dueDate, r.payoutAmount
            )
            FROM Round r
            JOIN r.group g
            WHERE r.beneficiaryMembership.user.id = :userId
              AND r.status <> org.exemple.daretbe.entity.RoundStatus.CLOSED
            ORDER BY r.dueDate ASC
            """)
    List<NextPayoutProjection> findEarliestUpcomingPayouts(
            @Param("userId") Long userId, Pageable pageable);

    @Query("""
            SELECT new org.exemple.daretbe.repository.projection.GroupSummaryProjection(
                g.id,
                g.name,
                (SELECT COUNT(m2.id) FROM Membership m2 WHERE m2.group.id = g.id),
                g.status,
                m.role,
                COALESCE((
                    SELECT SUM(c.amount)
                    FROM Contribution c
                    WHERE c.round.group.id = g.id
                      AND c.round.status = org.exemple.daretbe.entity.RoundStatus.CURRENT
                      AND c.status = org.exemple.daretbe.entity.ContributionStatus.CONFIRMED
                ), 0),
                g.monthlyAmount
            )
            FROM Membership m
            JOIN m.group g
            WHERE m.user.id = :userId
            ORDER BY m.joinedAt DESC
            """)
    List<GroupSummaryProjection> findUserGroupSummaries(@Param("userId") Long userId);

    @Query("""
            SELECT new org.exemple.daretbe.repository.projection.TransactionProjection(
                g.id,
                g.name,
                r.roundNumber,
                c.amount,
                COALESCE(c.confirmedAt, c.paidAt, c.updatedAt)
            )
            FROM Contribution c
            JOIN c.round r
            JOIN r.group g
            WHERE c.membership.user.id = :userId
              AND c.status = org.exemple.daretbe.entity.ContributionStatus.CONFIRMED
            ORDER BY COALESCE(c.confirmedAt, c.paidAt, c.updatedAt) DESC
            """)
    List<TransactionProjection> findRecentConfirmedContributions(
            @Param("userId") Long userId, Pageable pageable);

    @Query("""
            SELECT new org.exemple.daretbe.repository.projection.TransactionProjection(
                g.id,
                g.name,
                r.roundNumber,
                r.payoutAmount,
                COALESCE(r.paidOutAt, r.updatedAt)
            )
            FROM Round r
            JOIN r.group g
            WHERE r.beneficiaryMembership.user.id = :userId
              AND r.status = org.exemple.daretbe.entity.RoundStatus.CLOSED
            ORDER BY COALESCE(r.paidOutAt, r.updatedAt) DESC
            """)
    List<TransactionProjection> findRecentClosedPayouts(
            @Param("userId") Long userId, Pageable pageable);
}
