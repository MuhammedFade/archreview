package com.archreview.dashboard;

import com.archreview.audit.AuditEntry;
import com.archreview.audit.AuditEventRepository;
import com.archreview.request.RequestStatus;
import com.archreview.request.ReviewRequestRepository;
import com.archreview.review.ChecklistCategory;
import com.archreview.review.FindingRepository;
import com.archreview.review.RiskLevel;
import com.archreview.user.AppUser;
import com.archreview.user.CurrentUser;
import java.time.Duration;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Portfolio view. Reviewers and admins see everything; submitters see their own requests. */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final ReviewRequestRepository requests;
    private final FindingRepository findings;
    private final AuditEventRepository audit;
    private final CurrentUser currentUser;

    public DashboardController(ReviewRequestRepository requests, FindingRepository findings,
                               AuditEventRepository audit, CurrentUser currentUser) {
        this.requests = requests;
        this.findings = findings;
        this.audit = audit;
        this.currentUser = currentUser;
    }

    public record CategoryCount(ChecklistCategory category, long gaps) {}

    public record Dashboard(Map<RequestStatus, Long> byStatus, Map<RiskLevel, Long> byRisk, long total,
                            long awaitingReview, long assignedToMe, Double averageDaysToDecision,
                            List<CategoryCount> topGapCategories, List<AuditEntry> recentActivity) {}

    @GetMapping
    @Transactional(readOnly = true)
    public Dashboard get() {
        AppUser me = currentUser.get();
        Long scope = me.isStaff() ? null : me.getId();

        Map<RequestStatus, Long> byStatus = new EnumMap<>(RequestStatus.class);
        for (RequestStatus s : RequestStatus.values()) {
            byStatus.put(s, 0L);
        }
        requests.countByStatus(scope).forEach(c -> byStatus.put(c.getStatus(), c.getCount()));

        Map<RiskLevel, Long> byRisk = new EnumMap<>(RiskLevel.class);
        for (RiskLevel l : RiskLevel.values()) {
            byRisk.put(l, 0L);
        }
        requests.countByRiskLevel(scope).forEach(c -> byRisk.put(c.getRiskLevel(), c.getCount()));

        Double avgDays = requests.decisionTimes(scope).stream()
                .mapToDouble(t -> Duration.between(t.getSubmittedAt(), t.getDecidedAt()).toMinutes() / 1440.0)
                .average().stream().boxed().findFirst().map(d -> Math.round(d * 10) / 10.0).orElse(null);

        List<CategoryCount> gaps = findings.gapsByCategory(scope).stream().limit(5)
                .map(g -> new CategoryCount(g.getCategory(), g.getCount())).toList();
        List<AuditEntry> recent = audit.recent(scope, PageRequest.of(0, 10)).stream()
                .map(e -> AuditEntry.from(e, true)).toList();

        long total = byStatus.values().stream().mapToLong(Long::longValue).sum();
        long assignedToMe = me.isStaff() ? requests.countByReviewerIdAndStatus(me.getId(), RequestStatus.IN_REVIEW) : 0;
        long awaiting = byStatus.get(RequestStatus.SUBMITTED);
        return new Dashboard(byStatus, byRisk, total, awaiting, assignedToMe, avgDays, gaps, recent);
    }
}
