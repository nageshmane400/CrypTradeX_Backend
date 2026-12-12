package com.trading.controller;

import com.trading.exception.UserException;
import com.trading.modal.Notification;
import com.trading.modal.User;
import com.trading.response.ApiResponse;
import com.trading.service.NotificationService;
import com.trading.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private UserService userService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> getUserNotifications(
            @RequestHeader("Authorization") String jwt
    ) throws UserException {
        User user = userService.findUserProfileByJwt(jwt);
        List<Notification> notifications = notificationService.getUserNotifications(user.getId());
        long unreadCount = notificationService.getUnreadCount(user.getId());

        Map<String, Object> res = new HashMap<>();
        res.put("notifications", notifications);
        res.put("unreadCount", unreadCount);
        return ResponseEntity.ok(res);
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<Notification> markAsRead(
            @RequestHeader("Authorization") String jwt,
            @PathVariable Long notificationId
    ) throws Exception {
        User user = userService.findUserProfileByJwt(jwt);
        Notification updated = notificationService.markAsRead(notificationId, user.getId());
        return ResponseEntity.ok(updated);
    }

    @PatchMapping("/read-all")
    public ResponseEntity<ApiResponse> markAllAsRead(
            @RequestHeader("Authorization") String jwt
    ) throws UserException {
        User user = userService.findUserProfileByJwt(jwt);
        notificationService.markAllAsRead(user.getId());
        return ResponseEntity.ok(new ApiResponse("All notifications marked as read", true));
    }
}
