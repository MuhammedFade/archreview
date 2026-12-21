package com.archreview.review;

import com.archreview.review.ReviewDtos.FindingForm;
import com.archreview.review.ReviewDtos.ReviewSheet;
import com.archreview.user.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/requests/{requestId}/review")
public class ReviewController {
    private final ReviewService reviews;
    private final CurrentUser currentUser;

    public ReviewController(ReviewService reviews, CurrentUser currentUser) {
        this.reviews = reviews;
        this.currentUser = currentUser;
    }

    @GetMapping
    public ReviewSheet sheet(@PathVariable Long requestId) {
        return reviews.sheet(requestId, currentUser.get());
    }

    @PutMapping("/findings/{itemId}")
    public ReviewSheet record(@PathVariable Long requestId, @PathVariable Long itemId,
                              @Valid @RequestBody FindingForm form) {
        return reviews.record(requestId, itemId, form, currentUser.get());
    }
}
