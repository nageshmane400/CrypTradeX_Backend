package com.trading.service;

import com.trading.modal.Notification;

import java.math.BigDecimal;
import java.util.List;

public interface NotificationService {
    Notification createNotification(Long fromUserId, Long toUserId, String type, String title, String message, BigDecimal amount);

    List<Notification> getUserNotifications(Long userId);

    long getUnreadCount(Long userId);

    Notification markAsRead(Long notificationId, Long userId) throws Exception;

    void markAllAsRead(Long userId);
}
