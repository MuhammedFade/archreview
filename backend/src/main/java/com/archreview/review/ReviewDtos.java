package com.archreview.review;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class ReviewDtos {
    private ReviewDtos() {
    }

    public record FindingForm(@NotNull FindingResult result, @Size(max = 5000) String comment) {}

    public record ChecklistItemForm(
            @NotBlank @Size(max = 20) @Pattern(regexp = "[A-Z]{2,6}-\\d{2,3}", message = "use a code like SEC-01") String code,
            @NotNull ChecklistCategory category,
            @NotBlank @Size(max = 500) String question,
            @Size(max = 2000) String guidance,
            @Min(1) @Max(5) int weight,
            boolean critical,
            Boolean active,
            @Min(0) int sortOrder) {}

    public record ChecklistItemView(Long id, String code, ChecklistCategory category, String question,
                                    String guidance, int weight, boolean critical, boolean active, int sortOrder) {
        public static ChecklistItemView from(ChecklistItem i) {
            return new ChecklistItemView(i.getId(), i.getCode(), i.getCategory(), i.getQuestion(), i.getGuidance(),
                    i.getWeight(), i.isCritical(), i.isActive(), i.getSortOrder());
        }
    }

    public record ReviewItem(ChecklistItemView item, FindingResult result, String comment,
                             String assessedBy, Instant assessedAt) {}

    public record CategoryProgress(ChecklistCategory category, int total, int assessed, int gaps) {}

    public record ReviewSheet(Long requestId, List<ReviewItem> items, List<CategoryProgress> categories,
                              int riskScore, RiskLevel riskLevel, int assessedCount, int totalCount, int gapCount,
                              boolean criticalGap, List<String> approvalBlockers, boolean canAssess) {}
}
