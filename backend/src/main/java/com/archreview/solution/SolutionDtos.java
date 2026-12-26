package com.archreview.solution;

import com.archreview.request.AuthModel;
import com.archreview.request.DataClassification;
import com.archreview.request.HostingModel;
import com.archreview.request.Intake;
import com.archreview.request.ReviewRequest;
import com.archreview.review.RiskLevel;
import java.time.Instant;
import java.util.Set;

/**
 * What everyone can see about an approved solution. It leaves out the parts of a request that
 * stay between the requester and reviewers: findings, comments, files, history, connection
 * details and encryption specifics.
 */
public final class SolutionDtos {
    private SolutionDtos() {
    }

    public record Summary(Long id, String title, String vendor, String purpose, Intake.ProductType productType,
                          Intake.ApplicationType applicationType, HostingModel hostingModel,
                          DataClassification dataClassification, Boolean usesAi, Set<Intake.UserType> userTypes,
                          Set<Intake.AccessMethod> accessMethods, Set<Intake.DataType> dataTypes,
                          RiskLevel riskLevel, Instant approvedAt) {
        static Summary from(ReviewRequest r) {
            Intake i = r.getIntake();
            return new Summary(r.getId(), r.getTitle(), r.getVendor(), r.getPurpose(),
                    i == null ? null : i.productType(), i == null ? null : i.applicationType(),
                    r.getHostingModel(), r.getDataClassification(), i == null ? null : i.usesAi(),
                    i == null ? Set.of() : orEmpty(i.userTypes()), i == null ? Set.of() : orEmpty(i.accessMethods()),
                    i == null ? Set.of() : orEmpty(i.dataTypes()), r.getRiskLevel(), r.getDecidedAt());
        }
    }

    public record AiSummary(String model, Set<Intake.AiModelType> modelTypes, Intake.AiDataUse dataUse) {}

    public record Detail(Summary summary, String requirements, String requirementsFit, String assumptions,
                         String hostingLocation, Intake.Maintainer maintainedBy, String technicalSummary,
                         AuthModel authModel, String integrations, AiSummary ai, String approvalNote,
                         String requestedBy, String approvedBy) {
        static Detail from(ReviewRequest r) {
            Intake i = r.getIntake();
            AiSummary ai = i == null || !Boolean.TRUE.equals(i.usesAi()) || i.ai() == null ? null
                    : new AiSummary(i.ai().model(), orEmpty(i.ai().modelTypes()), i.ai().dataUse());
            return new Detail(Summary.from(r), i == null ? null : i.requirements(),
                    i == null ? null : i.requirementsFit(), i == null ? null : i.assumptions(),
                    i == null ? null : i.hostingLocation(), i == null ? null : i.maintainedBy(),
                    i == null ? null : i.technicalSummary(), r.getAuthModel(), r.getIntegrations(), ai,
                    r.getDecisionNote(), r.getSubmitter().getDisplayName(),
                    r.getReviewer() == null ? null : r.getReviewer().getDisplayName());
        }
    }

    private static <T> Set<T> orEmpty(Set<T> s) {
        return s == null ? Set.of() : s;
    }
}
