package org.exemple.daretbe.dto.dashboard;

import java.math.BigDecimal;

public record ProgressDto(
        BigDecimal confirmedAmount,
        BigDecimal expectedAmount,
        int percent) {}
