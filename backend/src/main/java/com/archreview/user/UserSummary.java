package com.archreview.user;

public record UserSummary(Long id, String email, String displayName, Role role) {
    public static UserSummary from(AppUser u) {
        return u == null ? null : new UserSummary(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole());
    }
}
