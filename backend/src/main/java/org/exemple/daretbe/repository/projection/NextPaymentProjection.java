package org.exemple.daretbe.repository.projection;

import java.math.BigDecimal;
import java.time.LocalDate;

public record NextPaymentProjection(
        Long groupId,
        String groupName,
        int roundNumber,
        LocalDate dueDate,
        BigDecimal amount) {}
