package com.archreview.audit;

import com.archreview.request.ReviewRequest;
import com.archreview.user.AppUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {
    private final AuditEventRepository events;

    public AuditService(AuditEventRepository events) {
        this.events = events;
    }

    /** Joins the caller's transaction so the audit row commits or rolls back with the change it describes. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(ReviewRequest request, AppUser actor, AuditAction action, String detail) {
        events.save(new AuditEvent(request, actor, action, detail));
    }
}
