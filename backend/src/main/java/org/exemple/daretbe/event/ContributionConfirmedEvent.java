package org.exemple.daretbe.event;

import java.math.BigDecimal;

public record ContributionConfirmedEvent(
        Long contributionId,
        Long groupId,
        String groupName,
        Long memberUserId,
        int roundNumber,
        BigDecimal amount) {}
