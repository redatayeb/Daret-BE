package org.exemple.daretbe.service;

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
import org.exemple.daretbe.entity.Contribution;
import org.exemple.daretbe.entity.DaretGroup;
import org.exemple.daretbe.entity.Membership;
import org.exemple.daretbe.entity.Round;
import org.exemple.daretbe.entity.User;
import org.exemple.daretbe.repository.ContributionRepository;
import org.exemple.daretbe.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationReminderJobTest {

    @Mock
    private SchedulerLockService schedulerLockService;

    @Mock
    private ContributionRepository contributionRepository;

    @Mock
    private NotificationRepository notificationRepository;

    private Clock fixedClock;
    private NotificationReminderJob job;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(Instant.parse("2026-12-10T09:00:00Z"), ZoneOffset.UTC);
        job = new NotificationReminderJob(
                schedulerLockService,
                contributionRepository,
                notificationRepository,
                new NotificationMessageTemplates(),
                fixedClock);
    }

    @Test
    void sendDailyReminders_insertsIdempotentRemindersAndOverdueNotifications() {
        DaretGroup group = DaretGroup.builder().id(10L).name("Family Daret").build();
        User u1 = User.builder().id(2L).fullName("Karim").build();
        Membership m1 = Membership.builder().id(100L).group(group).user(u1).build();

        Round upcomingRound = Round.builder()
                .id(20L).group(group).roundNumber(1).dueDate(LocalDate.of(2026, 12, 13)).build();
        Round overdueRound = Round.builder()
                .id(21L).group(group).roundNumber(1).dueDate(LocalDate.of(2026, 12, 8)).build();

        Contribution reminderContrib = Contribution.builder()
                .id(30L).round(upcomingRound).membership(m1).amount(new BigDecimal("500.00")).build();
        Contribution overdueContrib = Contribution.builder()
                .id(31L).round(overdueRound).membership(m1).amount(new BigDecimal("500.00")).build();

        when(schedulerLockService.tryAcquire(eq("daily_payment_reminders"), any())).thenReturn(true);
        when(contributionRepository.findPendingInCurrentRoundsByDueDate(LocalDate.of(2026, 12, 13)))
                .thenReturn(List.of(reminderContrib));
        when(contributionRepository.findOverdueInCurrentRounds(LocalDate.of(2026, 12, 10)))
                .thenReturn(List.of(overdueContrib));

        job.sendDailyReminders();

        verify(notificationRepository).insertIdempotent(
                eq(2L), eq("PAYMENT_REMINDER"), any(), any(), eq(10L), eq(30L), any(), eq("REMINDER:30"));
        verify(notificationRepository).insertIdempotent(
                eq(2L), eq("PAYMENT_OVERDUE"), any(), any(), eq(10L), eq(31L), any(), eq("OVERDUE:31"));
    }
}
