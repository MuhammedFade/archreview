package com.archreview.audit;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {
    @EntityGraph(attributePaths = "actor")
    List<AuditEvent> findByRequestIdOrderByCreatedAtAscIdAsc(Long requestId);

    @EntityGraph(attributePaths = {"actor", "request"})
    @Query("""
            select e from AuditEvent e
            where (:submitterId is null or e.request.submitter.id = :submitterId)
            order by e.createdAt desc, e.id desc""")
    List<AuditEvent> recent(Long submitterId, Pageable page);
}
