package org.exemple.daretbe.dto.membership;

import java.time.Instant;
import org.exemple.daretbe.entity.MembershipRole;

public record MemberResponse(
        Long id,
        Long userId,
        String fullName,
        String email,
        MembershipRole role,
        Integer payoutOrder,
        Instant joinedAt) {}
