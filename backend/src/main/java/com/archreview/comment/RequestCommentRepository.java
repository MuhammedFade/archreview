package com.archreview.comment;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RequestCommentRepository extends JpaRepository<RequestComment, Long> {
    @EntityGraph(attributePaths = "author")
    List<RequestComment> findByRequestIdOrderByCreatedAtAscIdAsc(Long requestId);
}
