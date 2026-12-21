package com.archreview.workflow;

import com.archreview.request.RequestStatus;
import com.archreview.user.Role;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * The review state machine, kept free of persistence so every rule can be unit tested.
 *
 * <pre>
 * DRAFT ──submit──▶ SUBMITTED ──start review──▶ IN_REVIEW ──approve──▶ APPROVED
 *   ▲                   ▲                          │  └────reject────▶ REJECTED
 *   │                   └───────submit─────────────┤
 *   │                              CHANGES_REQUESTED ◀──request changes
 * </pre>
 *
 * Separation of duties: nobody may review, approve or reject a request they submitted,
 * even an admin.
 */
public final class WorkflowPolicy {
    private WorkflowPolicy() {
    }

    /** Who is acting, relative to the request. */
    public record Actor(Role role, boolean owner, boolean assignedReviewer) {}

    public enum DenialKind { WRONG_STATE, NOT_PERMITTED }

    public record Denial(DenialKind kind, String message) {}

    private static final Set<RequestStatus> SUBMITTABLE = EnumSet.of(RequestStatus.DRAFT, RequestStatus.CHANGES_REQUESTED);

    public static Optional<Denial> check(WorkflowAction action, RequestStatus status, Actor actor) {
        return switch (action) {
            case SUBMIT -> {
                if (!SUBMITTABLE.contains(status)) {
                    yield wrongState("Only a draft or a request with changes requested can be submitted.");
                }
                yield actor.owner() ? Optional.empty() : notPermitted("Only the submitter can submit this request.");
            }
            case START_REVIEW -> {
                if (status != RequestStatus.SUBMITTED) {
                    yield wrongState("Only a submitted request can be picked up for review.");
                }
                if (!actor.role().isStaff()) {
                    yield notPermitted("Only reviewers can start a review.");
                }
                yield actor.owner() ? notPermitted("You can't review a request you submitted.") : Optional.empty();
            }
            case REQUEST_CHANGES, APPROVE, REJECT -> {
                if (status != RequestStatus.IN_REVIEW) {
                    yield wrongState("This decision can only be made while the request is in review.");
                }
                if (actor.owner()) {
                    yield notPermitted("You can't decide on a request you submitted.");
                }
                boolean allowed = actor.assignedReviewer() || actor.role() == Role.ADMIN;
                yield allowed ? Optional.empty() : notPermitted("Only the assigned reviewer or an admin can decide.");
            }
        };
    }

    public static Set<WorkflowAction> allowedActions(RequestStatus status, Actor actor) {
        EnumSet<WorkflowAction> allowed = EnumSet.noneOf(WorkflowAction.class);
        Arrays.stream(WorkflowAction.values())
                .filter(a -> check(a, status, actor).isEmpty())
                .forEach(allowed::add);
        return allowed;
    }

    /** Whether the actor may record checklist findings right now. */
    public static boolean canAssess(RequestStatus status, Actor actor) {
        return status == RequestStatus.IN_REVIEW && !actor.owner()
                && (actor.assignedReviewer() || actor.role() == Role.ADMIN);
    }

    private static Optional<Denial> wrongState(String message) {
        return Optional.of(new Denial(DenialKind.WRONG_STATE, message));
    }

    private static Optional<Denial> notPermitted(String message) {
        return Optional.of(new Denial(DenialKind.NOT_PERMITTED, message));
    }
}
