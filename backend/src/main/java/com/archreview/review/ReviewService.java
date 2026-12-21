package com.archreview.review;

import com.archreview.audit.AuditAction;
import com.archreview.audit.AuditService;
import com.archreview.common.ConflictException;
import com.archreview.common.ForbiddenException;
import com.archreview.common.NotFoundException;
import com.archreview.request.RequestAccess;
import com.archreview.request.RequestEvents;
import com.archreview.request.ReviewRequest;
import com.archreview.review.ReviewDtos.CategoryProgress;
import com.archreview.review.ReviewDtos.ChecklistItemView;
import com.archreview.review.ReviewDtos.ReviewItem;
import com.archreview.review.ReviewDtos.ReviewSheet;
import com.archreview.user.AppUser;
import com.archreview.workflow.WorkflowPolicy;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewService {
    private final RequestAccess access;
    private final ChecklistItemRepository items;
    private final FindingRepository findings;
    private final AuditService audit;
    private final RequestEvents events;

    public ReviewService(RequestAccess access, ChecklistItemRepository items, FindingRepository findings,
                         AuditService audit, RequestEvents events) {
        this.access = access;
        this.items = items;
        this.findings = findings;
        this.audit = audit;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public ReviewSheet sheet(Long requestId, AppUser viewer) {
        ReviewRequest r = access.load(requestId, viewer);
        return buildSheet(r, WorkflowPolicy.canAssess(r.getStatus(), RequestAccess.actor(r, viewer)));
    }

    @Transactional
    public ReviewSheet record(Long requestId, Long itemId, ReviewDtos.FindingForm form, AppUser actor) {
        ReviewRequest r = access.load(requestId, actor);
        if (!WorkflowPolicy.canAssess(r.getStatus(), RequestAccess.actor(r, actor))) {
            if (r.getStatus() != com.archreview.request.RequestStatus.IN_REVIEW) {
                throw new ConflictException("Findings can only be recorded while the request is in review.");
            }
            throw new ForbiddenException("Only the assigned reviewer or an admin can record findings.");
        }
        ChecklistItem item = items.findById(itemId)
                .filter(ChecklistItem::isActive)
                .orElseThrow(() -> new NotFoundException("Checklist item not found"));
        Finding f = findings.findByRequestIdAndItemId(requestId, itemId).orElseGet(() -> new Finding(r, item));
        String comment = form.comment() == null || form.comment().isBlank() ? null : form.comment().trim();
        f.record(form.result(), comment, actor);
        findings.save(f);
        recalculate(r);
        audit.record(r, actor, AuditAction.FINDING_RECORDED, item.getCode() + " marked " + form.result());
        events.changed(r, actor, "FINDING_RECORDED");
        return buildSheet(r, true);
    }

    /** Recomputes and stores the request's risk score from its findings on active checklist items. */
    @Transactional
    public RiskCalculator.Risk recalculate(ReviewRequest r) {
        Map<Long, ChecklistItem> active = activeById();
        List<RiskCalculator.Assessment> assessments = findings.findByRequestId(r.getId()).stream()
                .filter(f -> active.containsKey(f.getItem().getId()))
                .map(f -> new RiskCalculator.Assessment(f.getItem().getWeight(), f.getItem().isCritical(), f.getResult()))
                .toList();
        RiskCalculator.Risk risk = RiskCalculator.calculate(assessments, r.getDataClassification());
        if (risk.assessedCount() == 0) {
            r.setRiskScore(null);
            r.setRiskLevel(null);
        } else {
            r.setRiskScore(risk.score());
            r.setRiskLevel(risk.level());
        }
        return risk;
    }

    @Transactional(readOnly = true)
    public List<String> approvalBlockers(ReviewRequest r) {
        List<ChecklistItem> active = items.findByActiveTrueOrderBySortOrderAscIdAsc();
        return ApprovalGate.blockers(active, resultsByItem(r));
    }

    private ReviewSheet buildSheet(ReviewRequest r, boolean canAssess) {
        List<ChecklistItem> active = items.findByActiveTrueOrderBySortOrderAscIdAsc();
        Map<Long, Finding> byItem = findings.findByRequestId(r.getId()).stream()
                .collect(Collectors.toMap(f -> f.getItem().getId(), Function.identity()));

        List<ReviewItem> rows = new ArrayList<>();
        List<RiskCalculator.Assessment> assessments = new ArrayList<>();
        Map<ChecklistCategory, int[]> progress = new EnumMap<>(ChecklistCategory.class);
        Map<Long, FindingResult> results = new HashMap<>();
        for (ChecklistItem item : active) {
            Finding f = byItem.get(item.getId());
            int[] p = progress.computeIfAbsent(item.getCategory(), c -> new int[3]);
            p[0]++;
            if (f != null) {
                p[1]++;
                if (f.getResult() == FindingResult.GAP) {
                    p[2]++;
                }
                results.put(item.getId(), f.getResult());
                assessments.add(new RiskCalculator.Assessment(item.getWeight(), item.isCritical(), f.getResult()));
            }
            rows.add(new ReviewItem(ChecklistItemView.from(item), f == null ? null : f.getResult(),
                    f == null ? null : f.getComment(),
                    f == null ? null : f.getAssessedBy().getDisplayName(),
                    f == null ? null : f.getAssessedAt()));
        }
        List<CategoryProgress> categories = progress.entrySet().stream()
                .map(e -> new CategoryProgress(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2]))
                .toList();
        RiskCalculator.Risk risk = RiskCalculator.calculate(assessments, r.getDataClassification());
        return new ReviewSheet(r.getId(), rows, categories, risk.score(), risk.level(), risk.assessedCount(),
                active.size(), risk.gapCount(), risk.criticalGap(), ApprovalGate.blockers(active, results), canAssess);
    }

    private Map<Long, FindingResult> resultsByItem(ReviewRequest r) {
        Map<Long, FindingResult> m = new HashMap<>();
        findings.findByRequestId(r.getId()).forEach(f -> m.put(f.getItem().getId(), f.getResult()));
        return m;
    }

    private Map<Long, ChecklistItem> activeById() {
        return items.findByActiveTrueOrderBySortOrderAscIdAsc().stream()
                .collect(Collectors.toMap(ChecklistItem::getId, Function.identity()));
    }
}
