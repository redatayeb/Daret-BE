package org.exemple.daretbe.dto.membership;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.exemple.daretbe.entity.GroupStatus;
import org.exemple.daretbe.entity.MembershipRole;

public record MyGroupResponse(
        Long id,
        String name,
        String description,
        BigDecimal monthlyAmount,
        Integer maxMembers,
        GroupStatus status,
        LocalDate startDate,
        String inviteCode,
        MembershipRole myRole,
        Long ownerId,
        String ownerFullName,
        Instant createdAt,
        Instant updatedAt) {}
