package org.exemple.daretbe.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.exemple.daretbe.dto.dashboard.DashboardGroupDto;
import org.exemple.daretbe.dto.dashboard.DashboardResponse;
import org.exemple.daretbe.dto.dashboard.DashboardTransactionDto;
import org.exemple.daretbe.dto.dashboard.MonthlySavingsDto;
import org.exemple.daretbe.dto.dashboard.NextPaymentDto;
import org.exemple.daretbe.dto.dashboard.NextPayoutDto;
import org.exemple.daretbe.dto.dashboard.ProgressDto;
import org.exemple.daretbe.dto.dashboard.TransactionDirection;
import org.exemple.daretbe.dto.dashboard.TransactionType;
import org.exemple.daretbe.entity.GroupStatus;
import org.exemple.daretbe.repository.DashboardRepository;
import org.exemple.daretbe.repository.projection.GroupSummaryProjection;
import org.exemple.daretbe.repository.projection.NextPaymentProjection;
import org.exemple.daretbe.repository.projection.NextPayoutProjection;
import org.exemple.daretbe.service.DashboardService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private static final PageRequest TOP_ONE = PageRequest.of(0, 1);
    private static final PageRequest TOP_TEN = PageRequest.of(0, 10);

    private final DashboardRepository dashboardRepository;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(Long userId) {
        LocalDate today = LocalDate.now(clock);
        YearMonth currentMonth = YearMonth.from(today);
        YearMonth previousMonth = currentMonth.minusMonths(1);

        Instant monthStart = currentMonth.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant nextMonthStart = currentMonth.plusMonths(1).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant prevMonthStart = previousMonth.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        List<GroupSummaryProjection> groupProjections =
                dashboardRepository.findUserGroupSummaries(userId);

        BigDecimal totalSaved = scale(dashboardRepository.sumConfirmedByUserId(userId));
        BigDecimal thisMonthAmount =
                scale(dashboardRepository.sumConfirmedBetween(userId, monthStart, nextMonthStart));
        BigDecimal previousMonthAmount =
                scale(dashboardRepository.sumConfirmedBetween(userId, prevMonthStart, monthStart));

        Integer changePercent = computeChangePercent(thisMonthAmount, previousMonthAmount);

        NextPaymentDto nextPayment = dashboardRepository
                .findEarliestPendingPayments(userId, TOP_ONE)
                .stream()
                .findFirst()
                .map(p -> toNextPayment(p, today))
                .orElse(null);

        NextPayoutDto nextPayout = dashboardRepository
                .findEarliestUpcomingPayouts(userId, TOP_ONE)
                .stream()
                .findFirst()
                .map(p -> toNextPayout(p, today))
                .orElse(null);

        BigDecimal expectedAmount =
                scale(dashboardRepository.sumExpectedInNonDraftGroups(userId));
        int progressPercent = expectedAmount.compareTo(BigDecimal.ZERO) > 0
                ? totalSaved
                        .multiply(BigDecimal.valueOf(100))
                        .divide(expectedAmount, 0, RoundingMode.HALF_UP)
                        .min(BigDecimal.valueOf(100))
                        .intValue()
                : 0;

        List<DashboardGroupDto> groups = groupProjections.stream()
                .map(this::toGroupDto)
                .toList();

        List<DashboardTransactionDto> recentTransactions = Stream.concat(
                        dashboardRepository.findRecentConfirmedContributions(userId, TOP_TEN).stream()
                                .map(tx -> new DashboardTransactionDto(
                                        TransactionType.CONTRIBUTION,
                                        "Cotisation \"" + tx.groupName() + "\" — Tour #" + tx.roundNumber(),
                                        scale(tx.amount()),
                                        TransactionDirection.OUT,
                                        tx.date(),
                                        tx.groupId())),
                        dashboardRepository.findRecentClosedPayouts(userId, TOP_TEN).stream()
                                .map(tx -> new DashboardTransactionDto(
                                        TransactionType.PAYOUT,
                                        "Cagnotte reçue — \"" + tx.groupName() + "\"",
                                        scale(tx.amount()),
                                        TransactionDirection.IN,
                                        tx.date(),
                                        tx.groupId())))
                .sorted(Comparator.comparing(DashboardTransactionDto::date).reversed())
                .limit(10)
                .toList();

        return new DashboardResponse(
                groups.size(),
                totalSaved,
                new MonthlySavingsDto(thisMonthAmount, previousMonthAmount, changePercent),
                nextPayment,
                nextPayout,
                new ProgressDto(totalSaved, expectedAmount, progressPercent),
                groups,
                recentTransactions);
    }

    private Integer computeChangePercent(BigDecimal current, BigDecimal previous) {
        if (previous.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return current
                .subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous, 0, RoundingMode.HALF_UP)
                .intValue();
    }

    private NextPaymentDto toNextPayment(NextPaymentProjection p, LocalDate today) {
        long daysLeft = ChronoUnit.DAYS.between(today, p.dueDate());
        return new NextPaymentDto(
                p.groupId(),
                p.groupName(),
                p.roundNumber(),
                p.dueDate(),
                scale(p.amount()),
                daysLeft,
                today.isAfter(p.dueDate()));
    }

    private NextPayoutDto toNextPayout(NextPayoutProjection p, LocalDate today) {
        long daysLeft = Math.max(0, ChronoUnit.DAYS.between(today, p.expectedDate()));
        return new NextPayoutDto(
                p.groupId(),
                p.groupName(),
                p.roundNumber(),
                p.expectedDate(),
                scale(p.expectedAmount()),
                daysLeft);
    }

    private DashboardGroupDto toGroupDto(GroupSummaryProjection g) {
        BigDecimal collected = g.status() == GroupStatus.DRAFT
                ? scale(BigDecimal.ZERO)
                : scale(g.collectedAmount());
        BigDecimal pot = scale(g.monthlyAmount().multiply(BigDecimal.valueOf(g.memberCount())));
        return new DashboardGroupDto(
                g.id(), g.name(), g.memberCount(), g.status(), g.role(), collected, pot);
    }

    private BigDecimal scale(BigDecimal value) {
        return (value != null ? value : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }
}
