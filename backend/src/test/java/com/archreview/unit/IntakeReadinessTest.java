package com.archreview.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.archreview.request.DataClassification;
import com.archreview.request.Intake;
import com.archreview.request.Intake.DataType;
import com.archreview.request.IntakeReadiness;
import java.util.Set;
import org.junit.jupiter.api.Test;

class IntakeReadinessTest {

    private static Intake withDataTypes(Set<DataType> types) {
        return new Intake(null, null, null, null, null, null, null, null, null, null, types, null,
                null, null, null, null, null, null, null, null);
    }

    @Test
    void noIntakeAsksForTheWholeThing() {
        assertThat(IntakeReadiness.missing(null)).singleElement().asString().startsWith("Fill in the review intake");
    }

    @Test
    void anEmptyIntakeListsEverySection() {
        assertThat(IntakeReadiness.missing(withDataTypes(null)))
                .anyMatch(m -> m.startsWith("Requirements:"))
                .anyMatch(m -> m.startsWith("Solution:"))
                .anyMatch(m -> m.startsWith("Tags:"))
                .anyMatch(m -> m.startsWith("AI:"))
                .anyMatch(m -> m.startsWith("Data flow:"))
                .anyMatch(m -> m.startsWith("Encryption:"));
    }

    @Test
    void categoriesRaiseTheClassification() {
        assertThat(withDataTypes(Set.of(DataType.PUBLIC)).impliedClassification()).isEqualTo(DataClassification.PUBLIC);
        assertThat(withDataTypes(Set.of(DataType.INTERNAL, DataType.PERSONAL_DATA)).impliedClassification())
                .isEqualTo(DataClassification.CONFIDENTIAL);
        assertThat(withDataTypes(Set.of(DataType.INTERNAL, DataType.PAYMENT_CARD)).impliedClassification())
                .isEqualTo(DataClassification.RESTRICTED);
        assertThat(withDataTypes(Set.of()).impliedClassification()).isNull();
    }
}
