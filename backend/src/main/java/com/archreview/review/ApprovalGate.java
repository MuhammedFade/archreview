package com.archreview.review;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Decides whether a review is complete enough to approve, and explains why not. */
public final class ApprovalGate {
    private ApprovalGate() {
    }

    /**
     * @param activeItems the checklist items currently in use
     * @param resultsByItemId the recorded result for each item id
     * @return the reasons approval is blocked; empty when it may be approved
     */
    public static List<String> blockers(List<ChecklistItem> activeItems, Map<Long, FindingResult> resultsByItemId) {
        List<String> reasons = new ArrayList<>();
        long unassessed = activeItems.stream().filter(i -> resultsByItemId.get(i.getId()) == null).count();
        if (unassessed > 0) {
            reasons.add(unassessed + (unassessed == 1 ? " checklist item has" : " checklist items have")
                    + " not been assessed.");
        }
        activeItems.stream()
                .filter(ChecklistItem::isCritical)
                .filter(i -> resultsByItemId.get(i.getId()) == FindingResult.GAP)
                .forEach(i -> reasons.add("Critical gap on " + i.getCode() + ": " + i.getQuestion()));
        return reasons;
    }
}
