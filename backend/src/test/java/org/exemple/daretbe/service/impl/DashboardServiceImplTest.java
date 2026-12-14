package org.exemple.daretbe.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.exemple.daretbe.dto.dashboard.DashboardResponse;
import org.exemple.daretbe.dto.dashboard.TransactionDirection;
import org.exemple.daretbe.dto.dashboard.TransactionType;
import org.exemple.daretbe.entity.GroupStatus;
import org.exemple.daretbe.entity.MembershipRole;
import org.exemple.daretbe.repository.DashboardRepository;
import org.exemple.daretbe.repository.projection.GroupSummaryProjection;
import org.exemple.daretbe.repository.projection.NextPaymentProjection;
import org.exemple.daretbe.repository.projection.NextPayoutProjection;
import org.exemple.daretbe.repository.projection.TransactionProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplTest {

    @Mock
    private DashboardRepository dashboardRepository;

    private Clock fixedClock;
    private DashboardServiceImpl service;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);
        service = new DashboardServiceImpl(dashboardRepository, fixedClock);
    }

    @Test
    void getDashboard_newUserWithNoGroups_returnsZerosAndEmptyLists() {
        when(dashboardRepository.findUserGroupSummaries(1L)).thenReturn(List.of());
        when(dashboardRepository.sumConfirmedByUserId(1L)).thenReturn(BigDecimal.ZERO);
        when(dashboardRepository.sumConfirmedBetween(eq(1L), any(), any()))
                .thenReturn(BigDecimal.ZERO);
        when(dashboardRepository.findEarliestPendingPayments(eq(1L), any())).thenReturn(List.of());
        when(dashboardRepository.findEarliestUpcomingPayouts(eq(1L), any())).thenReturn(List.of());
        when(dashboardRepository.sumExpectedInNonDraftGroups(1L)).thenReturn(BigDecimal.ZERO);
        when(dashboardRepository.findRecentConfirmedContributions(eq(1L), any())).thenReturn(List.of());
        when(dashboardRepository.findRecentClosedPayouts(eq(1L), any())).thenReturn(List.of());

        DashboardResponse response = service.getDashboard(1L);

        assertThat(response.groupsCount()).isZero();
        assertThat(response.totalSaved()).isEqualByComparingTo("0.00");
        assertThat(response.thisMonth().changePercent()).isNull();
        assertThat(response.nextPayment()).isNull();
        assertThat(response.nextPayout()).isNull();
        assertThat(response.progress().percent()).isZero();
        assertThat(response.groups()).isEmpty();
        assertThat(response.recentTransactions()).isEmpty();
    }

    @Test
    void getDashboard_computesMonthBoundariesOverdueAndBothNextActions() {
        Instant decStart = Instant.parse("2026-12-01T00:00:00Z");
        Instant janStart = Instant.parse("2027-01-01T00:00:00Z");
        Instant novStart = Instant.parse("2026-11-01T00:00:00Z");

        when(dashboardRepository.findUserGroupSummaries(1L)).thenReturn(List.of(
                new GroupSummaryProjection(
                        10L, "Active Group", 4, GroupStatus.ACTIVE, MembershipRole.MEMBER,
                        new BigDecimal("2000"), new BigDecimal("1000")),
                new GroupSummaryProjection(
                        11L, "Draft Group", 2, GroupStatus.DRAFT, MembershipRole.ORGANIZER,
                        new BigDecimal("500"), new BigDecimal("500"))));

        when(dashboardRepository.sumConfirmedByUserId(1L)).thenReturn(new BigDecimal("3000"));
        when(dashboardRepository.sumConfirmedBetween(1L, decStart, janStart))
                .thenReturn(new BigDecimal("1000"));
        when(dashboardRepository.sumConfirmedBetween(1L, novStart, decStart))
                .thenReturn(BigDecimal.ZERO);

        when(dashboardRepository.findEarliestPendingPayments(eq(1L), any())).thenReturn(List.of(
                new NextPaymentProjection(10L, "Active Group", 2, LocalDate.of(2026, 12, 5), new BigDecimal("1000"))));
        when(dashboardRepository.findEarliestUpcomingPayouts(eq(1L), any())).thenReturn(List.of(
                new NextPayoutProjection(10L, "Active Group", 3, LocalDate.of(2027, 1, 15), new BigDecimal("4000"))));
        when(dashboardRepository.sumExpectedInNonDraftGroups(1L)).thenReturn(new BigDecimal("4000"));

        when(dashboardRepository.findRecentConfirmedContributions(eq(1L), any())).thenReturn(List.of(
                new TransactionProjection(10L, "Active Group", 1, new BigDecimal("1000"), Instant.parse("2026-12-01T12:00:00Z"))));
        when(dashboardRepository.findRecentClosedPayouts(eq(1L), any())).thenReturn(List.of(
                new TransactionProjection(10L, "Active Group", 1, new BigDecimal("4000"), Instant.parse("2026-12-02T12:00:00Z"))));

        DashboardResponse response = service.getDashboard(1L);

        verify(dashboardRepository).sumConfirmedBetween(1L, decStart, janStart);
        verify(dashboardRepository).sumConfirmedBetween(1L, novStart, decStart);

        assertThat(response.groupsCount()).isEqualTo(2);
        assertThat(response.totalSaved()).isEqualByComparingTo("3000.00");
        assertThat(response.thisMonth().amount()).isEqualByComparingTo("1000.00");
        assertThat(response.thisMonth().previousMonthAmount()).isEqualByComparingTo("0.00");
        assertThat(response.thisMonth().changePercent()).isNull();

        assertThat(response.nextPayment()).isNotNull();
        assertThat(response.nextPayment().overdue()).isTrue();
        assertThat(response.nextPayment().daysLeft()).isEqualTo(-5);

        assertThat(response.nextPayout()).isNotNull();
        assertThat(response.nextPayout().expectedAmount()).isEqualByComparingTo("4000.00");

        assertThat(response.progress().percent()).isEqualTo(75);
        assertThat(response.groups().get(1).collectedAmount()).isEqualByComparingTo("0.00");
        assertThat(response.groups().get(1).potAmount()).isEqualByComparingTo("1000.00");

        assertThat(response.recentTransactions()).hasSize(2);
        assertThat(response.recentTransactions().get(0).type()).isEqualTo(TransactionType.PAYOUT);
        assertThat(response.recentTransactions().get(0).direction()).isEqualTo(TransactionDirection.IN);
        assertThat(response.recentTransactions().get(1).type()).isEqualTo(TransactionType.CONTRIBUTION);
        assertThat(response.recentTransactions().get(1).direction()).isEqualTo(TransactionDirection.OUT);
    }
}
