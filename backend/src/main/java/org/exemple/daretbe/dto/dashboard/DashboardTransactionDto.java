package org.exemple.daretbe.dto.dashboard;

import java.math.BigDecimal;
import java.time.Instant;

public record DashboardTransactionDto(
        TransactionType type,
        String description,
        BigDecimal amount,
        TransactionDirection direction,
        Instant date,
        Long groupId) {}
