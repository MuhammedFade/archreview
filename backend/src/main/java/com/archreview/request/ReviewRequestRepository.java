package com.archreview.request;

import com.archreview.review.RiskLevel;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRequestRepository extends JpaRepository<ReviewRequest, Long>, JpaSpecificationExecutor<ReviewRequest> {

    @Override
    @EntityGraph(attributePaths = {"submitter", "reviewer"})
    Page<ReviewRequest> findAll(Specification<ReviewRequest> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"submitter", "reviewer"})
    Optional<ReviewRequest> findWithPeopleById(Long id);

    interface StatusCount {
        RequestStatus getStatus();
        long getCount();
    }

    interface RiskCount {
        RiskLevel getRiskLevel();
        long getCount();
    }

    @Query("""
            select r.status as status, count(r) as count from ReviewRequest r
            where (:submitterId is null or r.submitter.id = :submitterId)
            group by r.status""")
    List<StatusCount> countByStatus(@Param("submitterId") Long submitterId);

    @Query("""
            select r.riskLevel as riskLevel, count(r) as count from ReviewRequest r
            where r.riskLevel is not null and r.status <> com.archreview.request.RequestStatus.DRAFT
              and (:submitterId is null or r.submitter.id = :submitterId)
            group by r.riskLevel""")
    List<RiskCount> countByRiskLevel(@Param("submitterId") Long submitterId);

    @Query("""
            select r.submittedAt as submittedAt, r.decidedAt as decidedAt from ReviewRequest r
            where r.decidedAt is not null and r.submittedAt is not null
              and (:submitterId is null or r.submitter.id = :submitterId)""")
    List<DecisionTimes> decisionTimes(@Param("submitterId") Long submitterId);

    interface DecisionTimes {
        Instant getSubmittedAt();
        Instant getDecidedAt();
    }

    long countByReviewerIdAndStatus(Long reviewerId, RequestStatus status);

    long countByStatus(RequestStatus status);

    @EntityGraph(attributePaths = {"submitter", "reviewer"})
    List<ReviewRequest> findByStatus(RequestStatus status);
}
