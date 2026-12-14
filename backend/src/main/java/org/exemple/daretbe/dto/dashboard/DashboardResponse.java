package org.exemple.daretbe.dto.dashboard;

import java.math.BigDecimal;
import java.util.List;

public record DashboardResponse(
        long groupsCount,
        BigDecimal totalSaved,
        MonthlySavingsDto thisMonth,
        NextPaymentDto nextPayment,
        NextPayoutDto nextPayout,
        ProgressDto progress,
        List<DashboardGroupDto> groups,
        List<DashboardTransactionDto> recentTransactions) {}
