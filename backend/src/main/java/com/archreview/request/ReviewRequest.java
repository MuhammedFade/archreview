package com.archreview.request;

import com.archreview.review.RiskLevel;
import com.archreview.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import org.hibernate.annotations.ColumnTransformer;
import java.util.Objects;

@Entity
@Table(name = "review_request")
public class ReviewRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String vendor;

    @Column(nullable = false, columnDefinition = "text")
    private String purpose;

    @Enumerated(EnumType.STRING)
    @Column(name = "data_classification", nullable = false)
    private DataClassification dataClassification;

    @Enumerated(EnumType.STRING)
    @Column(name = "hosting_model", nullable = false)
    private HostingModel hostingModel;

    @Enumerated(EnumType.STRING)
    @Column(name = "auth_model", nullable = false)
    private AuthModel authModel;

    @Column(columnDefinition = "text")
    private String integrations;

    @Column(name = "expected_users")
    private Integer expectedUsers;

    /** The expanded review intake. Null on requests created before it existed. */
    @Convert(converter = IntakeJsonConverter.class)
    @ColumnTransformer(write = "?::jsonb")
    @Column(columnDefinition = "jsonb")
    private Intake intake;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RequestStatus status = RequestStatus.DRAFT;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submitter_id")
    private AppUser submitter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_id")
    private AppUser reviewer;

    @Column(name = "risk_score")
    private Integer riskScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level")
    private RiskLevel riskLevel;

    @Column(name = "decision_note", columnDefinition = "text")
    private String decisionNote;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    /** Optimistic locking: two reviewers acting on stale copies get a 409 instead of silently overwriting. */
    @Version
    private long version;

    protected ReviewRequest() {
    }

    public ReviewRequest(AppUser submitter) {
        this.submitter = submitter;
    }

    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    public boolean isOwnedBy(AppUser user) {
        return submitter.getId().equals(user.getId());
    }

    public boolean isAssignedTo(AppUser user) {
        return reviewer != null && reviewer.getId().equals(user.getId());
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getVendor() { return vendor; }
    public void setVendor(String vendor) { this.vendor = vendor; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }
    public DataClassification getDataClassification() { return dataClassification; }
    public void setDataClassification(DataClassification c) { this.dataClassification = c; }
    public HostingModel getHostingModel() { return hostingModel; }
    public void setHostingModel(HostingModel hostingModel) { this.hostingModel = hostingModel; }
    public AuthModel getAuthModel() { return authModel; }
    public void setAuthModel(AuthModel authModel) { this.authModel = authModel; }
    public String getIntegrations() { return integrations; }
    public void setIntegrations(String integrations) { this.integrations = integrations; }
    public Integer getExpectedUsers() { return expectedUsers; }
    public void setExpectedUsers(Integer expectedUsers) { this.expectedUsers = expectedUsers; }
    public Intake getIntake() { return intake; }
    public void setIntake(Intake intake) { this.intake = intake; }
    public RequestStatus getStatus() { return status; }
    public void setStatus(RequestStatus status) { this.status = status; }
    public AppUser getSubmitter() { return submitter; }
    public AppUser getReviewer() { return reviewer; }
    public void setReviewer(AppUser reviewer) { this.reviewer = reviewer; }
    public Integer getRiskScore() { return riskScore; }
    public void setRiskScore(Integer riskScore) { this.riskScore = riskScore; }
    public RiskLevel getRiskLevel() { return riskLevel; }
    public void setRiskLevel(RiskLevel riskLevel) { this.riskLevel = riskLevel; }
    public String getDecisionNote() { return decisionNote; }
    public void setDecisionNote(String decisionNote) { this.decisionNote = decisionNote; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(Instant submittedAt) { this.submittedAt = submittedAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public void setDecidedAt(Instant decidedAt) { this.decidedAt = decidedAt; }
    public long getVersion() { return version; }

    @Override
    public boolean equals(Object o) {
        return o instanceof ReviewRequest other && id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
