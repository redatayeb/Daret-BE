package org.exemple.daretbe.dto.dashboard;

import java.math.BigDecimal;

public record MonthlySavingsDto(
        BigDecimal amount,
        BigDecimal previousMonthAmount,
        Integer changePercent) {}
