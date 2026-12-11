package com.example.harnness.User;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;

@Component
public class NotificationPool {

    private static final long POLL_INTERVAL_MILLIS = 100L;
    private static final long TIMEOUT_MILLIS = 3 * 60 * 1000L;

    private final AtomicLong nextNotificationId = new AtomicLong(1L);
    private final Map<Long, PendingNotification> notifications = new ConcurrentHashMap<>();

    public Long registerNotification(Long userId, String message) {
        Long notificationId = nextNotificationId.getAndIncrement();
        notifications.put(notificationId, new PendingNotification(userId, message));
        return notificationId;
    }

    public void solveNotification(Long userId, Long notificationId, String solution) {
        PendingNotification notification = notifications.get(notificationId);
        if (notification == null || !userId.equals(notification.userId())) {
            throw new IllegalArgumentException("Notification not found: " + notificationId);
        }
        notification.setSolution(solution);
    }

    public String waitForNotification(Long userId, Long notificationId) {
        PendingNotification notification = notifications.get(notificationId);
        if (notification == null || !userId.equals(notification.userId())) {
            return "-1";
        }

        long deadline = System.currentTimeMillis() + TIMEOUT_MILLIS;
        while (System.currentTimeMillis() < deadline) {
            String solution = notification.solution();
            if (solution != null) {
                notifications.remove(notificationId, notification);
                return solution;
            }

            try {
                Thread.sleep(POLL_INTERVAL_MILLIS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                notifications.remove(notificationId, notification);
                return "-1";
            }
        }

        notifications.remove(notificationId, notification);
        return "-1";
    }

    private static final class PendingNotification {
        private final Long userId;
        private final String message;
        private volatile String solution;

        private PendingNotification(Long userId, String message) {
            this.userId = userId;
            this.message = message;
        }

        private Long userId() {
            return userId;
        }

        @SuppressWarnings("unused")
        private String message() {
            return message;
        }

        private String solution() {
            return solution;
        }

        private void setSolution(String solution) {
            this.solution = solution;
        }
    }
}
