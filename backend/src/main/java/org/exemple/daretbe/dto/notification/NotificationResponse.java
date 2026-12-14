package org.exemple.daretbe.dto.notification;

import java.time.Instant;
import org.exemple.daretbe.entity.NotificationType;

public record NotificationResponse(
        Long id,
        NotificationType type,
        String title,
        String message,
        Long groupId,
        Long referenceId,
        Instant readAt,
        Instant createdAt,
        boolean read) {}
