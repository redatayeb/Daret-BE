package org.exemple.daretbe.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.exemple.daretbe.entity.DaretGroup;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DaretGroupRepository extends JpaRepository<DaretGroup, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT g FROM DaretGroup g WHERE g.id = :id")
    Optional<DaretGroup> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = "owner")
    Optional<DaretGroup> findWithOwnerById(Long id);

    @EntityGraph(attributePaths = "owner")
    Optional<DaretGroup> findWithOwnerByInviteCode(String inviteCode);

    boolean existsByInviteCode(String inviteCode);

    @EntityGraph(attributePaths = "owner")
    @Query("SELECT DISTINCT g FROM DaretGroup g WHERE g.owner.id = :userId OR EXISTS ("
            + "SELECT 1 FROM Membership m WHERE m.group = g AND m.user.id = :userId)")
    Page<DaretGroup> findAllAccessibleByUser(@Param("userId") Long userId, Pageable pageable);
}
