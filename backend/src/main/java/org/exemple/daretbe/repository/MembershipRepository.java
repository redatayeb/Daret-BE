package org.exemple.daretbe.repository;

import java.util.List;
import java.util.Optional;
import org.exemple.daretbe.entity.Membership;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MembershipRepository extends JpaRepository<Membership, Long> {

    List<Membership> findAllByGroupIdOrderByPayoutOrderAsc(Long groupId);

    @EntityGraph(attributePaths = "user")
    List<Membership> findAllWithUserByGroupIdOrderByPayoutOrderAsc(Long groupId);

    @EntityGraph(attributePaths = {"group", "group.owner"})
    List<Membership> findAllWithGroupByUserIdOrderByJoinedAtDesc(Long userId);

    Optional<Membership> findByGroupIdAndUserId(Long groupId, Long userId);

    boolean existsByGroupIdAndUserId(Long groupId, Long userId);

    long countByGroupId(Long groupId);

    @Query("SELECT COALESCE(MAX(m.payoutOrder), 0) FROM Membership m WHERE m.group.id = :groupId")
    int findMaxPayoutOrderByGroupId(@Param("groupId") Long groupId);
}
