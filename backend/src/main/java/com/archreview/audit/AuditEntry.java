package com.archreview.audit;

import com.archreview.user.UserSummary;
import java.time.Instant;

public record AuditEntry(Long id, Long requestId, String requestTitle, UserSummary actor, AuditAction action,
                         String detail, Instant at) {
    public static AuditEntry from(AuditEvent e, boolean withRequest) {
        return new AuditEntry(e.getId(), e.getRequest().getId(), withRequest ? e.getRequest().getTitle() : null,
                UserSummary.from(e.getActor()), e.getAction(), e.getDetail(), e.getCreatedAt());
    }
}
