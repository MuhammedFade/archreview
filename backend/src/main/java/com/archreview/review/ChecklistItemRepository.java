package com.archreview.review;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChecklistItemRepository extends JpaRepository<ChecklistItem, Long> {
    List<ChecklistItem> findByActiveTrueOrderBySortOrderAscIdAsc();

    List<ChecklistItem> findAllByOrderBySortOrderAscIdAsc();

    boolean existsByCodeIgnoreCase(String code);
}
