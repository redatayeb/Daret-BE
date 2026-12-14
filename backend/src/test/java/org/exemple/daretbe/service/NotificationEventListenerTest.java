package org.exemple.daretbe.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.exemple.daretbe.entity.Notification;
import org.exemple.daretbe.entity.NotificationType;
import org.exemple.daretbe.event.ContributionConfirmedEvent;
import org.exemple.daretbe.event.ContributionDeclaredEvent;
import org.exemple.daretbe.event.ContributionRejectedEvent;
import org.exemple.daretbe.event.GroupStartedEvent;
import org.exemple.daretbe.event.MemberJoinedEvent;
import org.exemple.daretbe.event.RoundClosedEvent;
import org.exemple.daretbe.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationEventListenerTest {

    @Mock
    private NotificationRepository notificationRepository;

    private NotificationEventListener listener;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC);
        listener = new NotificationEventListener(
                notificationRepository, new NotificationMessageTemplates(), clock);
    }

    @Test
    void onContributionDeclared_notifiesOrganizer() {
        listener.onContributionDeclared(new ContributionDeclaredEvent(
                30L, 10L, "Family Daret", 1L, 2L, "Karim", 1, new BigDecimal("500.00")));

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(1L);
        assertThat(captor.getValue().getType()).isEqualTo(NotificationType.PAYMENT_DECLARED);
    }

    @Test
    void onContributionConfirmed_notifiesMember() {
        listener.onContributionConfirmed(new ContributionConfirmedEvent(
                30L, 10L, "Family Daret", 2L, 1, new BigDecimal("500.00")));

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(2L);
        assertThat(captor.getValue().getType()).isEqualTo(NotificationType.PAYMENT_CONFIRMED);
    }

    @Test
    void onContributionRejected_notifiesMemberWithReason() {
        listener.onContributionRejected(new ContributionRejectedEvent(
                30L, 10L, "Family Daret", 2L, 1, "Reçu manquant"));

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(2L);
        assertThat(captor.getValue().getType()).isEqualTo(NotificationType.PAYMENT_REJECTED);
        assertThat(captor.getValue().getMessage()).contains("Reçu manquant");
    }

    @Test
    @SuppressWarnings("unchecked")
    void onRoundClosed_notifiesRecipientWithPayoutAndOthersWithRoundClosed() {
        listener.onRoundClosed(new RoundClosedEvent(
                20L, 10L, "Family Daret", 1, 2L, new BigDecimal("1500.00"), List.of(1L, 2L, 3L)));

        ArgumentCaptor<List<Notification>> captor = ArgumentCaptor.forClass(List.class);
        verify(notificationRepository).saveAll(captor.capture());
        List<Notification> saved = captor.getValue();
        assertThat(saved).hasSize(3);
        assertThat(saved.stream().filter(n -> n.getUserId().equals(2L)).findFirst().get().getType())
                .isEqualTo(NotificationType.PAYOUT_RECEIVED);
        assertThat(saved.stream().filter(n -> !n.getUserId().equals(2L)))
                .allMatch(n -> n.getType() == NotificationType.ROUND_CLOSED);
    }

    @Test
    @SuppressWarnings("unchecked")
    void onGroupStarted_notifiesAllMembers() {
        listener.onGroupStarted(new GroupStartedEvent(10L, "Family Daret", List.of(1L, 2L, 3L)));

        ArgumentCaptor<List<Notification>> captor = ArgumentCaptor.forClass(List.class);
        verify(notificationRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(3);
        assertThat(captor.getValue()).allMatch(n -> n.getType() == NotificationType.GROUP_STARTED);
    }

    @Test
    void onMemberJoined_notifiesOrganizer() {
        listener.onMemberJoined(new MemberJoinedEvent(10L, "Family Daret", 1L, 2L, "Karim"));

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(1L);
        assertThat(captor.getValue().getType()).isEqualTo(NotificationType.MEMBER_JOINED);
    }
}
