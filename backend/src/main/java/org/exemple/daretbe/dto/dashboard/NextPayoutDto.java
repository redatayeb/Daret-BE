package org.exemple.daretbe.dto.dashboard;

import java.math.BigDecimal;
import java.time.LocalDate;

public record NextPayoutDto(
        Long groupId,
        String groupName,
        int roundNumber,
        LocalDate expectedDate,
        BigDecimal expectedAmount,
        long daysLeft) {}
