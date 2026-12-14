package org.exemple.daretbe.repository;

import java.time.Instant;
import org.exemple.daretbe.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findAllByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<Notification> findAllByUserIdAndReadAtIsNullOrderByCreatedAtDesc(
            Long userId, Pageable pageable);

    long countByUserIdAndReadAtIsNull(Long userId);

    boolean existsByDedupKey(String dedupKey);

    @Modifying
    @Query("UPDATE Notification n SET n.readAt = :now WHERE n.userId = :userId AND n.readAt IS NULL")
    int markAllAsRead(@Param("userId") Long userId, @Param("now") Instant now);

    @Modifying
    @Query(
            value = """
                    INSERT INTO notification (user_id, type, title, message, group_id, reference_id, created_at, dedup_key)
                    VALUES (:userId, :type, :title, :message, :groupId, :referenceId, :createdAt, :dedupKey)
                    ON CONFLICT (dedup_key) WHERE dedup_key IS NOT NULL DO NOTHING
                    """,
            nativeQuery = true)
    int insertIdempotent(
            @Param("userId") Long userId,
            @Param("type") String type,
            @Param("title") String title,
            @Param("message") String message,
            @Param("groupId") Long groupId,
            @Param("referenceId") Long referenceId,
            @Param("createdAt") Instant createdAt,
            @Param("dedupKey") String dedupKey);
}
