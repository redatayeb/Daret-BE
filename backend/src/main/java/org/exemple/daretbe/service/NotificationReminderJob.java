package org.exemple.daretbe.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.exemple.daretbe.entity.Contribution;
import org.exemple.daretbe.entity.NotificationType;
import org.exemple.daretbe.repository.ContributionRepository;
import org.exemple.daretbe.repository.NotificationRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationReminderJob {

    private static final ZoneId CASABLANCA_ZONE = ZoneId.of("Africa/Casablanca");
    private static final String LOCK_NAME = "daily_payment_reminders";

    private final SchedulerLockService schedulerLockService;
    private final ContributionRepository contributionRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationMessageTemplates templates;
    private final Clock clock;

    @Scheduled(cron = "${app.notifications.reminder-cron:0 0 9 * * *}", zone = "Africa/Casablanca")
    @Transactional
    public void sendDailyReminders() {
        if (!schedulerLockService.tryAcquire(LOCK_NAME, Duration.ofMinutes(30))) {
            log.debug("Skipping payment reminder job; lock held by another instance");
            return;
        }

        LocalDate today = LocalDate.now(clock.withZone(CASABLANCA_ZONE));
        Instant now = Instant.now(clock);

        LocalDate reminderDate = today.plusDays(3);
        for (Contribution c : contributionRepository.findPendingInCurrentRoundsByDueDate(reminderDate)) {
            var tpl = templates.paymentReminder(
                    c.getRound().getGroup().getName(),
                    c.getRound().getRoundNumber(),
                    c.getRound().getDueDate(),
                    c.getAmount());
            notificationRepository.insertIdempotent(
                    c.getMembership().getUser().getId(),
                    NotificationType.PAYMENT_REMINDER.name(),
                    tpl.title(),
                    tpl.message(),
                    c.getRound().getGroup().getId(),
                    c.getId(),
                    now,
                    "REMINDER:" + c.getId());
        }

        for (Contribution c : contributionRepository.findOverdueInCurrentRounds(today)) {
            var tpl = templates.paymentOverdue(
                    c.getRound().getGroup().getName(),
                    c.getRound().getRoundNumber(),
                    c.getRound().getDueDate(),
                    c.getAmount());
            notificationRepository.insertIdempotent(
                    c.getMembership().getUser().getId(),
                    NotificationType.PAYMENT_OVERDUE.name(),
                    tpl.title(),
                    tpl.message(),
                    c.getRound().getGroup().getId(),
                    c.getId(),
                    now,
                    "OVERDUE:" + c.getId());
        }
    }
}
