package org.exemple.daretbe.service;

import org.exemple.daretbe.dto.notification.NotificationResponse;
import org.exemple.daretbe.dto.notification.UnreadCountResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface NotificationService {

    Page<NotificationResponse> listMyNotifications(Long userId, boolean unreadOnly, Pageable pageable);

    UnreadCountResponse getUnreadCount(Long userId);

    NotificationResponse markAsRead(Long notificationId, Long userId);

    void markAllAsRead(Long userId);

    void deleteNotification(Long notificationId, Long userId);
}
