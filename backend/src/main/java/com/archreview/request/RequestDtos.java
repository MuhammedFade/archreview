package com.archreview.request;

import com.archreview.attachment.AttachmentInfo;
import com.archreview.audit.AuditEntry;
import com.archreview.review.RiskLevel;
import com.archreview.user.UserSummary;
import com.archreview.workflow.WorkflowAction;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Set;

public final class RequestDtos {
    private RequestDtos() {
    }

    public record RequestForm(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 200) String vendor,
            @NotBlank @Size(max = 5000) String purpose,
            /** Required unless the intake's data types are picked; those decide it when present. */
            DataClassification dataClassification,
            @NotNull HostingModel hostingModel,
            @NotNull AuthModel authModel,
            @Size(max = 2000) String integrations,
            @PositiveOrZero @Max(10_000_000) Integer expectedUsers,
            @Valid Intake intake,
            /** The version the client last saw; required on update so stale edits are refused. */
            Long version) {}

    public record TransitionRequest(@NotNull WorkflowAction action, @Size(max = 5000) String note) {}

    public record AssignRequest(@NotNull Long reviewerId) {}

    public record CommentForm(@NotBlank @Size(max = 5000) String body) {}

    public record CommentView(Long id, UserSummary author, String body, Instant createdAt) {}

    public record Summary(Long id, String title, String vendor, RequestStatus status,
                          DataClassification dataClassification, Integer riskScore, RiskLevel riskLevel,
                          UserSummary submitter, UserSummary reviewer, Instant createdAt, Instant updatedAt,
                          Instant submittedAt) {
        public static Summary from(ReviewRequest r) {
            return new Summary(r.getId(), r.getTitle(), r.getVendor(), r.getStatus(), r.getDataClassification(),
                    r.getRiskScore(), r.getRiskLevel(), UserSummary.from(r.getSubmitter()),
                    UserSummary.from(r.getReviewer()), r.getCreatedAt(), r.getUpdatedAt(), r.getSubmittedAt());
        }
    }

    public record Permissions(boolean canEdit, boolean canDelete, boolean canAssess, boolean canAssign,
                              boolean canAttach) {}

    public record Detail(Long id, String title, String vendor, String purpose,
                         DataClassification dataClassification, HostingModel hostingModel, AuthModel authModel,
                         String integrations, Integer expectedUsers, Intake intake, List<String> intakeMissing,
                         RequestStatus status,
                         Integer riskScore, RiskLevel riskLevel, String decisionNote,
                         UserSummary submitter, UserSummary reviewer,
                         Instant createdAt, Instant updatedAt, Instant submittedAt, Instant decidedAt, long version,
                         Set<WorkflowAction> allowedActions, Permissions permissions,
                         List<AttachmentInfo> attachments, List<CommentView> comments, List<AuditEntry> history) {}
}
