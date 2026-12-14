package org.exemple.daretbe.service.impl;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.exemple.daretbe.entity.Notification;
import org.exemple.daretbe.mapper.NotificationMapper;
import org.exemple.daretbe.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationMapper notificationMapper;

    private NotificationServiceImpl service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC);
        service = new NotificationServiceImpl(notificationRepository, notificationMapper, clock);
    }

    @Test
    void markAsReadAndDelete_rejectsOtherUsers() {
        Notification otherUsersNotif = Notification.builder().id(99L).userId(1L).build();
        when(notificationRepository.findById(99L)).thenReturn(Optional.of(otherUsersNotif));

        assertThatThrownBy(() -> service.markAsRead(99L, 2L))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.deleteNotification(99L, 2L))
                .isInstanceOf(AccessDeniedException.class);
    }
}
