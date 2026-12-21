package com.archreview.review;

import com.archreview.common.ConflictException;
import com.archreview.common.NotFoundException;
import com.archreview.review.ReviewDtos.ChecklistItemForm;
import com.archreview.review.ReviewDtos.ChecklistItemView;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The configurable review template. Reading is open to everyone signed in; changes are admin-only. */
@RestController
@RequestMapping("/api/checklist")
public class ChecklistController {
    private final ChecklistItemRepository items;

    public ChecklistController(ChecklistItemRepository items) {
        this.items = items;
    }

    @GetMapping
    public List<ChecklistItemView> list(@RequestParam(defaultValue = "false") boolean includeInactive) {
        List<ChecklistItem> found = includeInactive
                ? items.findAllByOrderBySortOrderAscIdAsc()
                : items.findByActiveTrueOrderBySortOrderAscIdAsc();
        return found.stream().map(ChecklistItemView::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ChecklistItemView create(@Valid @RequestBody ChecklistItemForm form) {
        if (items.existsByCodeIgnoreCase(form.code())) {
            throw new ConflictException("A checklist item with code " + form.code() + " already exists.");
        }
        ChecklistItem item = new ChecklistItem(form.code(), form.category(), form.question().trim(),
                blankToNull(form.guidance()), form.weight(), form.critical(), form.sortOrder());
        if (form.active() != null) {
            item.setActive(form.active());
        }
        return ChecklistItemView.from(items.save(item));
    }

    /**
     * Updates an item in place. Retire an item by setting active=false rather than deleting it,
     * so past findings keep pointing at the question that was actually asked.
     */
    @PutMapping("/{id}")
    @Transactional
    public ChecklistItemView update(@PathVariable Long id, @Valid @RequestBody ChecklistItemForm form) {
        ChecklistItem item = items.findById(id).orElseThrow(() -> new NotFoundException("Checklist item not found"));
        if (!item.getCode().equalsIgnoreCase(form.code()) && items.existsByCodeIgnoreCase(form.code())) {
            throw new ConflictException("A checklist item with code " + form.code() + " already exists.");
        }
        item.setCode(form.code());
        item.setCategory(form.category());
        item.setQuestion(form.question().trim());
        item.setGuidance(blankToNull(form.guidance()));
        item.setWeight(form.weight());
        item.setCritical(form.critical());
        item.setSortOrder(form.sortOrder());
        if (form.active() != null) {
            item.setActive(form.active());
        }
        return ChecklistItemView.from(item);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
