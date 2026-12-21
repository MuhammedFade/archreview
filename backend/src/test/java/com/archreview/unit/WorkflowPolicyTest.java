package com.archreview.unit;

import static com.archreview.request.RequestStatus.APPROVED;
import static com.archreview.request.RequestStatus.CHANGES_REQUESTED;
import static com.archreview.request.RequestStatus.DRAFT;
import static com.archreview.request.RequestStatus.IN_REVIEW;
import static com.archreview.request.RequestStatus.REJECTED;
import static com.archreview.request.RequestStatus.SUBMITTED;
import static com.archreview.workflow.WorkflowAction.APPROVE;
import static com.archreview.workflow.WorkflowAction.REJECT;
import static com.archreview.workflow.WorkflowAction.REQUEST_CHANGES;
import static com.archreview.workflow.WorkflowAction.START_REVIEW;
import static com.archreview.workflow.WorkflowAction.SUBMIT;
import static org.assertj.core.api.Assertions.assertThat;

import com.archreview.request.RequestStatus;
import com.archreview.user.Role;
import com.archreview.workflow.WorkflowAction;
import com.archreview.workflow.WorkflowPolicy;
import com.archreview.workflow.WorkflowPolicy.Actor;
import com.archreview.workflow.WorkflowPolicy.DenialKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class WorkflowPolicyTest {
    private static final Actor OWNER = new Actor(Role.SUBMITTER, true, false);
    private static final Actor OTHER_SUBMITTER = new Actor(Role.SUBMITTER, false, false);
    private static final Actor REVIEWER = new Actor(Role.REVIEWER, false, false);
    private static final Actor ASSIGNED = new Actor(Role.REVIEWER, false, true);
    private static final Actor ADMIN = new Actor(Role.ADMIN, false, false);
    private static final Actor ADMIN_OWNER = new Actor(Role.ADMIN, true, false);

    @Test
    void ownerCanSubmitDraftsAndResubmitChanges() {
        assertThat(WorkflowPolicy.check(SUBMIT, DRAFT, OWNER)).isEmpty();
        assertThat(WorkflowPolicy.check(SUBMIT, CHANGES_REQUESTED, OWNER)).isEmpty();
    }

    @Test
    void nobodyElseCanSubmit() {
        assertThat(WorkflowPolicy.check(SUBMIT, DRAFT, ADMIN)).get()
                .extracting(WorkflowPolicy.Denial::kind).isEqualTo(DenialKind.NOT_PERMITTED);
    }

    @ParameterizedTest
    @EnumSource(value = RequestStatus.class, names = {"SUBMITTED", "IN_REVIEW", "APPROVED", "REJECTED"})
    void submitIsRefusedInOtherStates(RequestStatus status) {
        assertThat(WorkflowPolicy.check(SUBMIT, status, OWNER)).get()
                .extracting(WorkflowPolicy.Denial::kind).isEqualTo(DenialKind.WRONG_STATE);
    }

    @Test
    void anyReviewerCanPickUpASubmittedRequest() {
        assertThat(WorkflowPolicy.check(START_REVIEW, SUBMITTED, REVIEWER)).isEmpty();
        assertThat(WorkflowPolicy.check(START_REVIEW, SUBMITTED, ADMIN)).isEmpty();
        assertThat(WorkflowPolicy.check(START_REVIEW, SUBMITTED, OTHER_SUBMITTER)).isPresent();
    }

    @Test
    void separationOfDutiesAppliesEvenToAdmins() {
        assertThat(WorkflowPolicy.check(START_REVIEW, SUBMITTED, ADMIN_OWNER)).isPresent();
        assertThat(WorkflowPolicy.check(APPROVE, IN_REVIEW, ADMIN_OWNER)).isPresent();
        assertThat(WorkflowPolicy.canAssess(IN_REVIEW, ADMIN_OWNER)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = WorkflowAction.class, names = {"REQUEST_CHANGES", "APPROVE", "REJECT"})
    void onlyTheAssignedReviewerOrAnAdminDecides(WorkflowAction decision) {
        assertThat(WorkflowPolicy.check(decision, IN_REVIEW, ASSIGNED)).isEmpty();
        assertThat(WorkflowPolicy.check(decision, IN_REVIEW, ADMIN)).isEmpty();
        assertThat(WorkflowPolicy.check(decision, IN_REVIEW, REVIEWER)).get()
                .extracting(WorkflowPolicy.Denial::kind).isEqualTo(DenialKind.NOT_PERMITTED);
        assertThat(WorkflowPolicy.check(decision, SUBMITTED, ASSIGNED)).get()
                .extracting(WorkflowPolicy.Denial::kind).isEqualTo(DenialKind.WRONG_STATE);
    }

    @Test
    void closedRequestsAllowNothing() {
        assertThat(WorkflowPolicy.allowedActions(APPROVED, ADMIN)).isEmpty();
        assertThat(WorkflowPolicy.allowedActions(REJECTED, OWNER)).isEmpty();
    }

    @Test
    void allowedActionsMatchTheRole() {
        assertThat(WorkflowPolicy.allowedActions(IN_REVIEW, ASSIGNED)).containsExactlyInAnyOrder(REQUEST_CHANGES, APPROVE, REJECT);
        assertThat(WorkflowPolicy.allowedActions(DRAFT, OWNER)).containsExactly(SUBMIT);
        assertThat(WorkflowPolicy.allowedActions(SUBMITTED, OWNER)).isEmpty();
    }

    @Test
    void everyActionLandsInItsTargetState() {
        assertThat(SUBMIT.target()).isEqualTo(SUBMITTED);
        assertThat(START_REVIEW.target()).isEqualTo(IN_REVIEW);
        assertThat(REQUEST_CHANGES.target()).isEqualTo(CHANGES_REQUESTED);
        assertThat(APPROVE.target()).isEqualTo(APPROVED);
        assertThat(REJECT.target()).isEqualTo(REJECTED);
        assertThat(REJECT.requiresNote()).isTrue();
        assertThat(APPROVE.requiresNote()).isFalse();
    }

    @Test
    void onlyAssignedReviewerOrAdminCanAssessWhileInReview() {
        assertThat(WorkflowPolicy.canAssess(IN_REVIEW, ASSIGNED)).isTrue();
        assertThat(WorkflowPolicy.canAssess(IN_REVIEW, ADMIN)).isTrue();
        assertThat(WorkflowPolicy.canAssess(IN_REVIEW, REVIEWER)).isFalse();
        assertThat(WorkflowPolicy.canAssess(SUBMITTED, ASSIGNED)).isFalse();
    }
}
