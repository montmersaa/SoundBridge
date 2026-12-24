package com.soundbridge.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

/**
 * Pushes live updates to a user's open browser sessions. Best effort: a failed push is logged and
 * never interrupts the work that triggered it, and the REST endpoints stay the source of truth.
 */
@Service
public class NotificationService {

    /** Clients subscribe to /user/queue/transfers. */
    public static final String TRANSFERS_QUEUE = "/queue/transfers";

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final SimpMessagingTemplate messaging;

    public NotificationService(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    public void sendToUser(String userId, String queue, Object payload) {
        try {
            messaging.convertAndSendToUser(userId, queue, payload);
        } catch (RuntimeException e) {
            log.warn("Could not push {} to user {}: {}", queue, userId, e.getMessage());
        }
    }
}
