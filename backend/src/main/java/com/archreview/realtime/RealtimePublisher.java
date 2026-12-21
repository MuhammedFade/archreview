package com.archreview.realtime;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class RealtimePublisher {
    public static final String STAFF_TOPIC = "/topic/requests";
    public static final String USER_QUEUE = "/queue/requests";

    private final SimpMessagingTemplate messaging;

    public RealtimePublisher(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    /** AFTER_COMMIT means a rolled-back change never reaches anyone's screen. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRequestChanged(RequestChangedEvent event) {
        messaging.convertAndSend(STAFF_TOPIC, event);
        messaging.convertAndSendToUser(event.submitterEmail(), USER_QUEUE, event);
    }
}
