package org.exemple.daretbe.event;

import java.math.BigDecimal;
import java.util.List;

public record RoundClosedEvent(
        Long roundId,
        Long groupId,
        String groupName,
        int roundNumber,
        Long recipientUserId,
        BigDecimal payoutAmount,
        List<Long> memberUserIds) {}
