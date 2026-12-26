package com.archreview.request;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Lists what a requester still has to answer before a request can be submitted.
 * Drafts can be saved with gaps; submission is refused until this list is empty.
 */
public final class IntakeReadiness {
    private IntakeReadiness() {
    }

    public static List<String> missing(Intake i) {
        List<String> missing = new ArrayList<>();
        if (i == null) {
            missing.add("Fill in the review intake: requirements, solution details, tags, AI use, data flow and encryption.");
            return missing;
        }
        if (blank(i.requirements())) missing.add("Requirements: list what the solution needs to do.");
        if (blank(i.requirementsFit())) missing.add("Requirements: explain how the chosen solution meets them.");
        if (i.applicationType() == null) missing.add("Solution: choose the type of application.");
        if (blank(i.hostingLocation())) missing.add("Solution: say where it is hosted (provider, region or data center).");
        if (i.maintainedBy() == null) missing.add("Solution: say who is responsible for maintaining it.");
        if (blank(i.technicalSummary())) missing.add("Solution: add a technical summary.");

        if (empty(i.userTypes())) missing.add("Tags: pick at least one user type.");
        if (empty(i.accessMethods())) missing.add("Tags: pick at least one way users access it.");
        if (i.impliedClassification() == null) missing.add("Tags: pick the types of data it handles.");
        if (i.productType() == null) missing.add("Tags: choose the product type.");

        if (i.usesAi() == null) {
            missing.add("AI: say whether the solution uses AI.");
        } else if (i.usesAi()) {
            Intake.AiDetails ai = i.ai();
            if (ai == null || blank(ai.model())) missing.add("AI: name the model or AI service.");
            if (ai == null || empty(ai.modelTypes())) missing.add("AI: choose the type of model.");
            if (ai == null || ai.dataUse() == null) missing.add("AI: say whether data is used for processing only or also for training.");
            if (ai == null || ai.sensitiveDataShared() == null) missing.add("AI: say whether sensitive data is shared with the model.");
            else if (ai.sensitiveDataShared() && blank(ai.sensitiveDataDetails())) {
                missing.add("AI: describe the sensitive data shared with the model.");
            }
        }

        if (blank(i.dataFlowSummary()) && empty(i.connections())) {
            missing.add("Data flow: describe how data moves, or list the connections.");
        }
        if (i.connections() != null) {
            for (int n = 0; n < i.connections().size(); n++) {
                Intake.Connection c = i.connections().get(n);
                if (blank(c.source()) || blank(c.destination()) || blank(c.protocol())) {
                    missing.add("Data flow: connection " + (n + 1) + " needs a source, destination and protocol.");
                }
            }
        }

        if (i.storesData() == null) {
            missing.add("Encryption: say whether the solution stores data.");
        } else if (i.storesData()) {
            Intake.StorageEncryption s = i.storage();
            if (s == null || empty(s.storageTypes())) missing.add("Encryption: choose the type of storage.");
            if (s == null || empty(s.encryptionLevels())) missing.add("Encryption: say how stored data is encrypted.");
            if (s == null || s.keyManagement() == null) missing.add("Encryption: say who manages the encryption keys.");
        }
        if (i.transit() == null || i.transit().minimumTls() == null) {
            missing.add("Encryption: choose the minimum TLS version for data in transit.");
        }
        return missing;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static boolean empty(Collection<?> c) {
        return c == null || c.isEmpty();
    }
}
