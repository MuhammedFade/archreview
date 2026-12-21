package com.archreview.review;

import com.archreview.request.DataClassification;
import java.util.Collection;

/**
 * Turns checklist findings into a 0-100 risk score.
 *
 * <p>The base score is the share of assessed weight that has a gap, so a gap on a weight-5
 * item counts five times as much as one on a weight-1 item, and N/A items drop out entirely.
 * That share is then scaled by how sensitive the data is: the same gaps matter more for a
 * system holding restricted data than for one holding public data. Any gap on a critical item
 * puts the request at HIGH or above, whatever the arithmetic says.
 */
public final class RiskCalculator {
    private RiskCalculator() {
    }

    /** One assessed checklist item, reduced to what the score needs. */
    public record Assessment(int weight, boolean critical, FindingResult result) {}

    public record Risk(int score, RiskLevel level, int assessedCount, int gapCount, boolean criticalGap) {}

    public static double sensitivityFactor(DataClassification classification) {
        return switch (classification) {
            case PUBLIC -> 0.5;
            case INTERNAL -> 0.75;
            case CONFIDENTIAL -> 1.0;
            case RESTRICTED -> 1.25;
        };
    }

    public static Risk calculate(Collection<Assessment> assessments, DataClassification classification) {
        int assessedWeight = 0;
        int gapWeight = 0;
        int assessed = 0;
        int gaps = 0;
        boolean criticalGap = false;
        for (Assessment a : assessments) {
            if (a.result() == null) {
                continue;
            }
            assessed++;
            if (a.result() == FindingResult.NOT_APPLICABLE) {
                continue;
            }
            assessedWeight += a.weight();
            if (a.result() == FindingResult.GAP) {
                gaps++;
                gapWeight += a.weight();
                criticalGap |= a.critical();
            }
        }
        double base = assessedWeight == 0 ? 0 : 100.0 * gapWeight / assessedWeight;
        int score = (int) Math.min(100, Math.round(base * sensitivityFactor(classification)));
        RiskLevel level = levelFor(score);
        if (criticalGap) {
            level = level.atLeast(RiskLevel.HIGH);
        }
        return new Risk(score, level, assessed, gaps, criticalGap);
    }

    public static RiskLevel levelFor(int score) {
        if (score < 25) {
            return RiskLevel.LOW;
        }
        if (score < 50) {
            return RiskLevel.MEDIUM;
        }
        if (score < 75) {
            return RiskLevel.HIGH;
        }
        return RiskLevel.CRITICAL;
    }
}
