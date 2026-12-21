package com.archreview.review;

import com.archreview.request.ReviewRequest;
import com.archreview.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/** A reviewer's assessment of one checklist item for one request. */
@Entity
@Table(name = "finding")
public class Finding {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id")
    private ReviewRequest request;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id")
    private ChecklistItem item;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FindingResult result;

    @Column(columnDefinition = "text")
    private String comment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessed_by_id")
    private AppUser assessedBy;

    @Column(name = "assessed_at", nullable = false)
    private Instant assessedAt;

    protected Finding() {
    }

    public Finding(ReviewRequest request, ChecklistItem item) {
        this.request = request;
        this.item = item;
    }

    public void record(FindingResult result, String comment, AppUser by) {
        this.result = result;
        this.comment = comment;
        this.assessedBy = by;
        this.assessedAt = Instant.now();
    }

    public Long getId() { return id; }
    public ReviewRequest getRequest() { return request; }
    public ChecklistItem getItem() { return item; }
    public FindingResult getResult() { return result; }
    public String getComment() { return comment; }
    public AppUser getAssessedBy() { return assessedBy; }
    public Instant getAssessedAt() { return assessedAt; }
}
