package org.exemple.daretbe.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.exemple.daretbe.entity.Notification;
import org.exemple.daretbe.entity.NotificationType;
import org.exemple.daretbe.event.ContributionConfirmedEvent;
import org.exemple.daretbe.event.ContributionDeclaredEvent;
import org.exemple.daretbe.event.ContributionRejectedEvent;
import org.exemple.daretbe.event.GroupStartedEvent;
import org.exemple.daretbe.event.MemberJoinedEvent;
import org.exemple.daretbe.event.RoundClosedEvent;
import org.exemple.daretbe.repository.NotificationRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private final NotificationRepository notificationRepository;
    private final NotificationMessageTemplates templates;
    private final Clock clock;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onContributionDeclared(ContributionDeclaredEvent event) {
        safeExecute(() -> {
            if (event.organizerUserId().equals(event.payerUserId())) {
                return;
            }
            var tpl = templates.paymentDeclared(
                    event.payerName(), event.groupName(), event.roundNumber(), event.amount());
            saveNotification(
                    event.organizerUserId(),
                    NotificationType.PAYMENT_DECLARED,
                    tpl.title(),
                    tpl.message(),
                    event.groupId(),
                    event.contributionId());
        });
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onContributionConfirmed(ContributionConfirmedEvent event) {
        safeExecute(() -> {
            var tpl = templates.paymentConfirmed(
                    event.groupName(), event.roundNumber(), event.amount());
            saveNotification(
                    event.memberUserId(),
                    NotificationType.PAYMENT_CONFIRMED,
                    tpl.title(),
                    tpl.message(),
                    event.groupId(),
                    event.contributionId());
        });
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onContributionRejected(ContributionRejectedEvent event) {
        safeExecute(() -> {
            var tpl = templates.paymentRejected(
                    event.groupName(), event.roundNumber(), event.reason());
            saveNotification(
                    event.memberUserId(),
                    NotificationType.PAYMENT_REJECTED,
                    tpl.title(),
                    tpl.message(),
                    event.groupId(),
                    event.contributionId());
        });
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRoundClosed(RoundClosedEvent event) {
        safeExecute(() -> {
            Instant now = Instant.now(clock);
            List<Notification> notifications = new ArrayList<>();

            var payoutTpl = templates.payoutReceived(
                    event.groupName(), event.roundNumber(), event.payoutAmount());
            notifications.add(Notification.builder()
                    .userId(event.recipientUserId())
                    .type(NotificationType.PAYOUT_RECEIVED)
                    .title(payoutTpl.title())
                    .message(payoutTpl.message())
                    .groupId(event.groupId())
                    .referenceId(event.roundId())
                    .createdAt(now)
                    .build());

            var closedTpl = templates.roundClosed(event.groupName(), event.roundNumber());
            for (Long memberUserId : event.memberUserIds()) {
                if (memberUserId.equals(event.recipientUserId())) {
                    continue;
                }
                notifications.add(Notification.builder()
                        .userId(memberUserId)
                        .type(NotificationType.ROUND_CLOSED)
                        .title(closedTpl.title())
                        .message(closedTpl.message())
                        .groupId(event.groupId())
                        .referenceId(event.roundId())
                        .createdAt(now)
                        .build());
            }

            notificationRepository.saveAll(notifications);
        });
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onGroupStarted(GroupStartedEvent event) {
        safeExecute(() -> {
            Instant now = Instant.now(clock);
            var tpl = templates.groupStarted(event.groupName());
            List<Notification> notifications = event.memberUserIds().stream()
                    .map(userId -> Notification.builder()
                            .userId(userId)
                            .type(NotificationType.GROUP_STARTED)
                            .title(tpl.title())
                            .message(tpl.message())
                            .groupId(event.groupId())
                            .referenceId(event.groupId())
                            .createdAt(now)
                            .build())
                    .toList();
            notificationRepository.saveAll(notifications);
        });
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMemberJoined(MemberJoinedEvent event) {
        safeExecute(() -> {
            if (event.organizerUserId().equals(event.joinedUserId())) {
                return;
            }
            var tpl = templates.memberJoined(event.joinedUserName(), event.groupName());
            saveNotification(
                    event.organizerUserId(),
                    NotificationType.MEMBER_JOINED,
                    tpl.title(),
                    tpl.message(),
                    event.groupId(),
                    event.joinedUserId());
        });
    }

    private void saveNotification(
            Long userId,
            NotificationType type,
            String title,
            String message,
            Long groupId,
            Long referenceId) {
        notificationRepository.save(Notification.builder()
                .userId(userId)
                .type(type)
                .title(title)
                .message(message)
                .groupId(groupId)
                .referenceId(referenceId)
                .createdAt(Instant.now(clock))
                .build());
    }

    private void safeExecute(Runnable action) {
        try {
            action.run();
        } catch (Exception ex) {
            log.error("Failed to process notification event", ex);
        }
    }
}
