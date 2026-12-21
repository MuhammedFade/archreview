package com.archreview.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.archreview.request.DataClassification;
import com.archreview.review.FindingResult;
import com.archreview.review.RiskCalculator;
import com.archreview.review.RiskCalculator.Assessment;
import com.archreview.review.RiskLevel;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RiskCalculatorTest {

    private static Assessment pass(int w) {
        return new Assessment(w, false, FindingResult.PASS);
    }

    private static Assessment gap(int w) {
        return new Assessment(w, false, FindingResult.GAP);
    }

    @Test
    void noFindingsMeansZeroRisk() {
        var risk = RiskCalculator.calculate(List.of(), DataClassification.RESTRICTED);
        assertThat(risk.score()).isZero();
        assertThat(risk.level()).isEqualTo(RiskLevel.LOW);
        assertThat(risk.assessedCount()).isZero();
    }

    @Test
    void allPassingIsLowRisk() {
        var risk = RiskCalculator.calculate(List.of(pass(5), pass(3), pass(1)), DataClassification.RESTRICTED);
        assertThat(risk.score()).isZero();
        assertThat(risk.gapCount()).isZero();
    }

    @Test
    void scoreIsTheWeightedShareOfGaps() {
        // gap weight 4 of assessed weight 8 = 50%, confidential factor 1.0
        var risk = RiskCalculator.calculate(List.of(gap(4), pass(3), pass(1)), DataClassification.CONFIDENTIAL);
        assertThat(risk.score()).isEqualTo(50);
        assertThat(risk.level()).isEqualTo(RiskLevel.HIGH);
        assertThat(risk.gapCount()).isEqualTo(1);
    }

    @Test
    void heavierItemsCountMore() {
        var light = RiskCalculator.calculate(List.of(gap(1), pass(5)), DataClassification.CONFIDENTIAL);
        var heavy = RiskCalculator.calculate(List.of(gap(5), pass(1)), DataClassification.CONFIDENTIAL);
        assertThat(heavy.score()).isGreaterThan(light.score());
    }

    @Test
    void notApplicableItemsDropOutOfTheScore() {
        var withNa = RiskCalculator.calculate(
                List.of(gap(2), pass(2), new Assessment(5, true, FindingResult.NOT_APPLICABLE)),
                DataClassification.CONFIDENTIAL);
        assertThat(withNa.score()).isEqualTo(50);
        assertThat(withNa.assessedCount()).isEqualTo(3);
        assertThat(withNa.criticalGap()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"PUBLIC,25", "INTERNAL,38", "CONFIDENTIAL,50", "RESTRICTED,63"})
    void moreSensitiveDataRaisesTheScore(DataClassification classification, int expected) {
        var risk = RiskCalculator.calculate(List.of(gap(2), pass(2)), classification);
        assertThat(risk.score()).isEqualTo(expected);
    }

    @Test
    void scoreIsCappedAtOneHundred() {
        var risk = RiskCalculator.calculate(List.of(gap(5), gap(5)), DataClassification.RESTRICTED);
        assertThat(risk.score()).isEqualTo(100);
        assertThat(risk.level()).isEqualTo(RiskLevel.CRITICAL);
    }

    @Test
    void aCriticalGapIsAlwaysAtLeastHigh() {
        // 1 of 21 weight -> 5%, which alone would be LOW
        var risk = RiskCalculator.calculate(
                List.of(new Assessment(1, true, FindingResult.GAP), pass(5), pass(5), pass(5), pass(5)),
                DataClassification.CONFIDENTIAL);
        assertThat(risk.score()).isLessThan(25);
        assertThat(risk.criticalGap()).isTrue();
        assertThat(risk.level()).isEqualTo(RiskLevel.HIGH);
    }

    @ParameterizedTest
    @CsvSource({"0,LOW", "24,LOW", "25,MEDIUM", "49,MEDIUM", "50,HIGH", "74,HIGH", "75,CRITICAL", "100,CRITICAL"})
    void levelBoundaries(int score, RiskLevel level) {
        assertThat(RiskCalculator.levelFor(score)).isEqualTo(level);
    }
}
