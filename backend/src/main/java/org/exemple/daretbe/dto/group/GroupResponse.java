package org.exemple.daretbe.dto.group;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.exemple.daretbe.entity.GroupStatus;

public record GroupResponse(
        Long id,
        String name,
        String description,
        BigDecimal monthlyAmount,
        Integer maxMembers,
        GroupStatus status,
        LocalDate startDate,
        String inviteCode,
        Long ownerId,
        String ownerFullName,
        Instant createdAt,
        Instant updatedAt) {}
