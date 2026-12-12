package com.trading.repository;

import com.trading.modal.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByToUserIdOrderByCreatedAtDesc(Long toUserId);
    long countByToUserIdAndIsReadFalse(Long toUserId);
}
