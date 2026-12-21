package com.archreview.request;

import com.archreview.review.RiskLevel;
import com.archreview.user.AppUser;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/** Builds the search query for the request list from optional filters. */
public final class RequestSpecifications {
    private RequestSpecifications() {
    }

    public record Filter(List<RequestStatus> statuses, List<RiskLevel> riskLevels, String query,
                         boolean onlyMine, boolean assignedToMe) {}

    public static Specification<ReviewRequest> matching(Filter f, AppUser viewer) {
        return (root, cq, cb) -> {
            List<Predicate> where = new ArrayList<>();
            // Submitters only ever see their own requests, whatever filters they send.
            if (!viewer.isStaff() || f.onlyMine()) {
                where.add(cb.equal(root.get("submitter").get("id"), viewer.getId()));
            }
            if (f.assignedToMe()) {
                where.add(cb.equal(root.get("reviewer").get("id"), viewer.getId()));
            }
            if (f.statuses() != null && !f.statuses().isEmpty()) {
                where.add(root.get("status").in(f.statuses()));
            }
            if (f.riskLevels() != null && !f.riskLevels().isEmpty()) {
                where.add(root.get("riskLevel").in(f.riskLevels()));
            }
            if (f.query() != null && !f.query().isBlank()) {
                String like = "%" + f.query().trim().toLowerCase()
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                where.add(cb.or(
                        cb.like(cb.lower(root.get("title")), like, '\\'),
                        cb.like(cb.lower(root.get("vendor")), like, '\\'),
                        cb.like(cb.lower(root.get("purpose")), like, '\\')));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }
}
