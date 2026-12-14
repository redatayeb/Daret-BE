package org.exemple.daretbe.dto.dashboard;

import java.math.BigDecimal;
import org.exemple.daretbe.entity.GroupStatus;
import org.exemple.daretbe.entity.MembershipRole;

public record DashboardGroupDto(
        Long id,
        String name,
        long memberCount,
        GroupStatus status,
        MembershipRole role,
        BigDecimal collectedAmount,
        BigDecimal potAmount) {}
