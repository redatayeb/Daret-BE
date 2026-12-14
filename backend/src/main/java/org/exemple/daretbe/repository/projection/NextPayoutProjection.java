package org.exemple.daretbe.repository.projection;

import java.math.BigDecimal;
import java.time.LocalDate;

public record NextPayoutProjection(
        Long groupId,
        String groupName,
        int roundNumber,
        LocalDate expectedDate,
        BigDecimal expectedAmount) {}
