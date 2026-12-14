package org.exemple.daretbe.event;

import java.math.BigDecimal;

public record ContributionDeclaredEvent(
        Long contributionId,
        Long groupId,
        String groupName,
        Long organizerUserId,
        Long payerUserId,
        String payerName,
        int roundNumber,
        BigDecimal amount) {}
