package com.archreview.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.archreview.review.ApprovalGate;
import com.archreview.review.ChecklistCategory;
import com.archreview.review.ChecklistItem;
import com.archreview.review.FindingResult;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ApprovalGateTest {

    private static ChecklistItem item(long id, String code, boolean critical) throws Exception {
        ChecklistItem i = new ChecklistItem(code, ChecklistCategory.SECURITY, "Question " + code, null, 3, critical, 0);
        Field f = ChecklistItem.class.getDeclaredField("id");
        f.setAccessible(true);
        f.set(i, id);
        return i;
    }

    @Test
    void completeReviewWithoutCriticalGapsCanBeApproved() throws Exception {
        var items = List.of(item(1, "SEC-01", true), item(2, "SEC-02", false));
        var results = Map.of(1L, FindingResult.PASS, 2L, FindingResult.GAP);
        assertThat(ApprovalGate.blockers(items, results)).isEmpty();
    }

    @Test
    void unassessedItemsBlockApproval() throws Exception {
        var items = List.of(item(1, "SEC-01", false), item(2, "SEC-02", false), item(3, "SEC-03", false));
        assertThat(ApprovalGate.blockers(items, Map.of(1L, FindingResult.PASS)))
                .containsExactly("2 checklist items have not been assessed.");
    }

    @Test
    void criticalGapsBlockApprovalAndAreNamed() throws Exception {
        var items = List.of(item(1, "AUTH-01", true), item(2, "SEC-02", false));
        var results = Map.of(1L, FindingResult.GAP, 2L, FindingResult.NOT_APPLICABLE);
        assertThat(ApprovalGate.blockers(items, results)).singleElement().asString().startsWith("Critical gap on AUTH-01");
    }
}
