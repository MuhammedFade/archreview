package com.archreview.request;

import com.archreview.realtime.RequestChangedEvent;
import com.archreview.user.AppUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class RequestEvents {
    private final ApplicationEventPublisher publisher;

    public RequestEvents(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    public void changed(ReviewRequest r, AppUser actor, String type) {
        publisher.publishEvent(new RequestChangedEvent(r.getId(), type, r.getStatus(), actor.getDisplayName(),
                actor.getId(), r.getSubmitter().getEmail()));
    }
}
