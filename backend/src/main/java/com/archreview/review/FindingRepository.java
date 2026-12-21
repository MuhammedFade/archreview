package com.archreview.review;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FindingRepository extends JpaRepository<Finding, Long> {
    @EntityGraph(attributePaths = {"item", "assessedBy"})
    List<Finding> findByRequestId(Long requestId);

    Optional<Finding> findByRequestIdAndItemId(Long requestId, Long itemId);

    boolean existsByItemId(Long itemId);

    interface CategoryGapCount {
        ChecklistCategory getCategory();
        long getCount();
    }

    @Query("""
            select f.item.category as category, count(f) as count from Finding f
            where f.result = com.archreview.review.FindingResult.GAP
              and (:submitterId is null or f.request.submitter.id = :submitterId)
            group by f.item.category order by count(f) desc""")
    List<CategoryGapCount> gapsByCategory(Long submitterId);
}
