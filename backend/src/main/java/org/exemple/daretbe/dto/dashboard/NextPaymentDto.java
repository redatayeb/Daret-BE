package org.exemple.daretbe.dto.dashboard;

import java.math.BigDecimal;
import java.time.LocalDate;

public record NextPaymentDto(
        Long groupId,
        String groupName,
        int roundNumber,
        LocalDate dueDate,
        BigDecimal amount,
        long daysLeft,
        boolean overdue) {}
