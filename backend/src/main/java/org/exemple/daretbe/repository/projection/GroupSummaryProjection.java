package org.exemple.daretbe.repository.projection;

import java.math.BigDecimal;
import org.exemple.daretbe.entity.GroupStatus;
import org.exemple.daretbe.entity.MembershipRole;

public record GroupSummaryProjection(
        Long id,
        String name,
        long memberCount,
        GroupStatus status,
        MembershipRole role,
        BigDecimal collectedAmount,
        BigDecimal monthlyAmount) {}
