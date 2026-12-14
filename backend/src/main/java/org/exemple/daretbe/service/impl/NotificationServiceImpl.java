package org.exemple.daretbe.service.impl;

import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.exemple.daretbe.dto.notification.NotificationResponse;
import org.exemple.daretbe.dto.notification.UnreadCountResponse;
import org.exemple.daretbe.entity.Notification;
import org.exemple.daretbe.exception.ResourceNotFoundException;
import org.exemple.daretbe.mapper.NotificationMapper;
import org.exemple.daretbe.repository.NotificationRepository;
import org.exemple.daretbe.service.NotificationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationMapper notificationMapper;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public Page<NotificationResponse> listMyNotifications(
            Long userId, boolean unreadOnly, Pageable pageable) {
        Page<Notification> page = unreadOnly
                ? notificationRepository.findAllByUserIdAndReadAtIsNullOrderByCreatedAtDesc(
                        userId, pageable)
                : notificationRepository.findAllByUserIdOrderByCreatedAtDesc(userId, pageable);
        return page.map(notificationMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public UnreadCountResponse getUnreadCount(Long userId) {
        return new UnreadCountResponse(notificationRepository.countByUserIdAndReadAtIsNull(userId));
    }

    @Override
    @Transactional
    public NotificationResponse markAsRead(Long notificationId, Long userId) {
        Notification notification = findOwnedNotification(notificationId, userId);
        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now(clock));
            notification = notificationRepository.save(notification);
        }
        return notificationMapper.toResponse(notification);
    }

    @Override
    @Transactional
    public void markAllAsRead(Long userId) {
        notificationRepository.markAllAsRead(userId, Instant.now(clock));
    }

    @Override
    @Transactional
    public void deleteNotification(Long notificationId, Long userId) {
        Notification notification = findOwnedNotification(notificationId, userId);
        notificationRepository.delete(notification);
    }

    private Notification findOwnedNotification(Long notificationId, Long userId) {
        Notification notification = notificationRepository
                .findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found: " + notificationId));
        if (!notification.getUserId().equals(userId)) {
            throw new AccessDeniedException("You cannot access another user's notification");
        }
        return notification;
    }
}
