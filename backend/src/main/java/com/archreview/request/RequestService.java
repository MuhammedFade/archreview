package com.archreview.request;

import com.archreview.attachment.AttachmentRepository;
import com.archreview.audit.AuditAction;
import com.archreview.audit.AuditEntry;
import com.archreview.audit.AuditEventRepository;
import com.archreview.audit.AuditService;
import com.archreview.comment.RequestComment;
import com.archreview.comment.RequestCommentRepository;
import com.archreview.common.BadRequestException;
import com.archreview.common.ConflictException;
import com.archreview.common.ForbiddenException;
import com.archreview.common.NotFoundException;
import com.archreview.common.PageResponse;
import com.archreview.request.RequestDtos.CommentView;
import com.archreview.request.RequestDtos.Detail;
import com.archreview.request.RequestDtos.Permissions;
import com.archreview.request.RequestDtos.RequestForm;
import com.archreview.request.RequestDtos.Summary;
import com.archreview.review.ReviewService;
import com.archreview.user.AppUser;
import com.archreview.user.Role;
import com.archreview.user.UserRepository;
import com.archreview.user.UserSummary;
import com.archreview.workflow.WorkflowAction;
import com.archreview.workflow.WorkflowPolicy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RequestService {
    private static final Set<DataClassification> NEEDS_DOCUMENT =
            Set.of(DataClassification.CONFIDENTIAL, DataClassification.RESTRICTED);

    private final ReviewRequestRepository requests;
    private final RequestAccess access;
    private final AuditService audit;
    private final AuditEventRepository auditEvents;
    private final RequestCommentRepository comments;
    private final AttachmentRepository attachments;
    private final UserRepository users;
    private final ReviewService reviews;
    private final RequestEvents events;

    public RequestService(ReviewRequestRepository requests, RequestAccess access, AuditService audit,
                          AuditEventRepository auditEvents, RequestCommentRepository comments,
                          AttachmentRepository attachments, UserRepository users, ReviewService reviews,
                          RequestEvents events) {
        this.requests = requests;
        this.access = access;
        this.audit = audit;
        this.auditEvents = auditEvents;
        this.comments = comments;
        this.attachments = attachments;
        this.users = users;
        this.reviews = reviews;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public PageResponse<Summary> search(RequestSpecifications.Filter filter, Pageable page, AppUser viewer) {
        return PageResponse.of(requests.findAll(RequestSpecifications.matching(filter, viewer), page), Summary::from);
    }

    @Transactional
    public Detail create(RequestForm form, AppUser actor) {
        ReviewRequest r = new ReviewRequest(actor);
        apply(r, form);
        requests.save(r);
        audit.record(r, actor, AuditAction.CREATED, null);
        events.changed(r, actor, "CREATED");
        return detail(r, actor);
    }

    @Transactional(readOnly = true)
    public Detail get(Long id, AppUser viewer) {
        return detail(access.load(id, viewer), viewer);
    }

    @Transactional
    public Detail update(Long id, RequestForm form, AppUser actor) {
        ReviewRequest r = access.load(id, actor);
        if (!r.isOwnedBy(actor)) {
            throw new ForbiddenException("Only the submitter can edit this request.");
        }
        if (!r.getStatus().isEditableBySubmitter()) {
            throw new ConflictException("The request can only be edited while it is a draft or has changes requested.");
        }
        if (form.version() == null) {
            throw new BadRequestException("version is required when updating a request.");
        }
        if (form.version() != r.getVersion()) {
            throw new ConflictException("This request was changed by someone else. Reload it and try again.");
        }
        DataClassification before = r.getDataClassification();
        List<String> changed = changedFields(r, form);
        apply(r, form);
        if (before != r.getDataClassification()) {
            reviews.recalculate(r);
        }
        audit.record(r, actor, AuditAction.UPDATED, changed.isEmpty() ? null : "Changed " + String.join(", ", changed));
        requests.flush();
        events.changed(r, actor, "UPDATED");
        return detail(r, actor);
    }

    @Transactional
    public void delete(Long id, AppUser actor) {
        ReviewRequest r = access.load(id, actor);
        if (!r.isOwnedBy(actor) || r.getStatus() != RequestStatus.DRAFT) {
            throw new ConflictException("Only the submitter can delete a request, and only while it is a draft.");
        }
        requests.delete(r);
    }

    @Transactional
    public Detail transition(Long id, RequestDtos.TransitionRequest t, AppUser actor) {
        ReviewRequest r = access.load(id, actor);
        WorkflowAction action = t.action();
        WorkflowPolicy.check(action, r.getStatus(), RequestAccess.actor(r, actor)).ifPresent(d -> {
            if (d.kind() == WorkflowPolicy.DenialKind.NOT_PERMITTED) {
                throw new ForbiddenException(d.message());
            }
            throw new ConflictException(d.message());
        });
        String note = t.note() == null || t.note().isBlank() ? null : t.note().trim();
        if (action.requiresNote() && note == null) {
            throw new BadRequestException("Add a note explaining what needs to change.");
        }

        Instant now = Instant.now();
        switch (action) {
            case SUBMIT -> {
                List<String> missing = IntakeReadiness.missing(r.getIntake());
                if (!missing.isEmpty()) {
                    throw new ConflictException("Finish the review intake before submitting.", missing);
                }
                if (NEEDS_DOCUMENT.contains(r.getDataClassification()) && attachments.countByRequestId(r.getId()) == 0) {
                    throw new ConflictException("Requests that handle confidential or restricted data need an "
                            + "architecture diagram or security document attached before they can be submitted.");
                }
                if (r.getSubmittedAt() == null) {
                    r.setSubmittedAt(now);
                }
            }
            case START_REVIEW -> r.setReviewer(actor);
            case APPROVE -> {
                List<String> blockers = reviews.approvalBlockers(r);
                if (!blockers.isEmpty()) {
                    throw new ConflictException("This request can't be approved yet.", blockers);
                }
                r.setDecidedAt(now);
                r.setDecisionNote(note);
            }
            case REJECT -> {
                r.setDecidedAt(now);
                r.setDecisionNote(note);
            }
            case REQUEST_CHANGES -> r.setDecisionNote(note);
        }
        r.setStatus(action.target());
        audit.record(r, actor, auditAction(action), note);
        requests.flush();
        events.changed(r, actor, action.name());
        return detail(r, actor);
    }

    @Transactional
    public Detail assign(Long id, Long reviewerId, AppUser actor) {
        if (actor.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Only admins can reassign reviews.");
        }
        ReviewRequest r = access.load(id, actor);
        if (r.getStatus() != RequestStatus.SUBMITTED && r.getStatus() != RequestStatus.IN_REVIEW) {
            throw new ConflictException("Only submitted requests or reviews in progress can be reassigned.");
        }
        AppUser reviewer = users.findById(reviewerId).orElseThrow(() -> new NotFoundException("Reviewer not found"));
        if (!reviewer.isStaff()) {
            throw new BadRequestException(reviewer.getDisplayName() + " is not a reviewer.");
        }
        if (r.isOwnedBy(reviewer)) {
            throw new BadRequestException("A request can't be assigned to the person who submitted it.");
        }
        r.setReviewer(reviewer);
        r.setStatus(RequestStatus.IN_REVIEW);
        audit.record(r, actor, AuditAction.REASSIGNED, "Assigned to " + reviewer.getDisplayName());
        requests.flush();
        events.changed(r, actor, "REASSIGNED");
        return detail(r, actor);
    }

    @Transactional
    public CommentView comment(Long id, String body, AppUser actor) {
        ReviewRequest r = access.load(id, actor);
        RequestComment c = comments.save(new RequestComment(r, actor, body.trim()));
        audit.record(r, actor, AuditAction.COMMENTED, null);
        events.changed(r, actor, "COMMENTED");
        return new CommentView(c.getId(), UserSummary.from(actor), c.getBody(), c.getCreatedAt());
    }

    private Detail detail(ReviewRequest r, AppUser viewer) {
        WorkflowPolicy.Actor actor = RequestAccess.actor(r, viewer);
        boolean owner = r.isOwnedBy(viewer);
        boolean editable = owner && r.getStatus().isEditableBySubmitter();
        Permissions perms = new Permissions(
                editable,
                owner && r.getStatus() == RequestStatus.DRAFT,
                WorkflowPolicy.canAssess(r.getStatus(), actor),
                viewer.getRole() == Role.ADMIN
                        && (r.getStatus() == RequestStatus.SUBMITTED || r.getStatus() == RequestStatus.IN_REVIEW),
                !r.getStatus().isClosed() && (editable || viewer.isStaff()));
        List<CommentView> commentViews = r.getId() == null ? List.of()
                : comments.findByRequestIdOrderByCreatedAtAscIdAsc(r.getId()).stream()
                .map(c -> new CommentView(c.getId(), UserSummary.from(c.getAuthor()), c.getBody(), c.getCreatedAt()))
                .toList();
        List<AuditEntry> history = auditEvents.findByRequestIdOrderByCreatedAtAscIdAsc(r.getId()).stream()
                .map(e -> AuditEntry.from(e, false)).toList();
        return new Detail(r.getId(), r.getTitle(), r.getVendor(), r.getPurpose(), r.getDataClassification(),
                r.getHostingModel(), r.getAuthModel(), r.getIntegrations(), r.getExpectedUsers(), r.getIntake(),
                r.getStatus().isEditableBySubmitter() ? IntakeReadiness.missing(r.getIntake()) : List.of(), r.getStatus(),
                r.getRiskScore(), r.getRiskLevel(), r.getDecisionNote(), UserSummary.from(r.getSubmitter()),
                UserSummary.from(r.getReviewer()), r.getCreatedAt(), r.getUpdatedAt(), r.getSubmittedAt(),
                r.getDecidedAt(), r.getVersion(), WorkflowPolicy.allowedActions(r.getStatus(), actor), perms,
                attachments.listInfo(r.getId()), commentViews, history);
    }

    private static void apply(ReviewRequest r, RequestForm f) {
        r.setTitle(f.title().trim());
        r.setVendor(f.vendor().trim());
        r.setPurpose(f.purpose().trim());
        r.setDataClassification(classification(f));
        r.setHostingModel(f.hostingModel());
        r.setAuthModel(f.authModel());
        r.setIntegrations(f.integrations() == null || f.integrations().isBlank() ? null : f.integrations().trim());
        r.setExpectedUsers(f.expectedUsers());
        r.setIntake(f.intake());
    }

    /** The data types picked in the intake decide the classification; the old single field is the fallback. */
    private static DataClassification classification(RequestForm f) {
        DataClassification implied = f.intake() == null ? null : f.intake().impliedClassification();
        if (implied != null) {
            return implied;
        }
        if (f.dataClassification() == null) {
            throw new BadRequestException("Pick the types of data the solution handles.");
        }
        return f.dataClassification();
    }

    private static List<String> changedFields(ReviewRequest r, RequestForm f) {
        List<String> changed = new ArrayList<>();
        if (!Objects.equals(r.getTitle(), f.title().trim())) changed.add("title");
        if (!Objects.equals(r.getVendor(), f.vendor().trim())) changed.add("vendor");
        if (!Objects.equals(r.getPurpose(), f.purpose().trim())) changed.add("purpose");
        if (r.getDataClassification() != classification(f)) changed.add("data classification");
        if (r.getHostingModel() != f.hostingModel()) changed.add("hosting");
        if (r.getAuthModel() != f.authModel()) changed.add("authentication");
        String integrations = f.integrations() == null || f.integrations().isBlank() ? null : f.integrations().trim();
        if (!Objects.equals(r.getIntegrations(), integrations)) changed.add("integrations");
        if (!Objects.equals(r.getExpectedUsers(), f.expectedUsers())) changed.add("expected users");
        if (!Objects.equals(r.getIntake(), f.intake())) changed.add("review intake");
        return changed;
    }

    private static AuditAction auditAction(WorkflowAction a) {
        return switch (a) {
            case SUBMIT -> AuditAction.SUBMITTED;
            case START_REVIEW -> AuditAction.REVIEW_STARTED;
            case REQUEST_CHANGES -> AuditAction.CHANGES_REQUESTED;
            case APPROVE -> AuditAction.APPROVED;
            case REJECT -> AuditAction.REJECTED;
        };
    }
}
