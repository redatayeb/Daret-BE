package org.exemple.daretbe.repository.projection;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionProjection(
        Long groupId,
        String groupName,
        int roundNumber,
        BigDecimal amount,
        Instant date) {}
