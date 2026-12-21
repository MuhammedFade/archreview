package com.archreview.user;

import com.archreview.common.ForbiddenException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Resolves the signed-in user from the JWT. Roles are always re-read from the database,
 * so a role change by an admin takes effect on the next request rather than at token expiry.
 */
@Component
public class CurrentUser {
    private final UserRepository users;

    public CurrentUser(UserRepository users) {
        this.users = users;
    }

    public AppUser get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            throw new ForbiddenException("Not signed in");
        }
        Number uid = jwt.getClaim("uid");
        if (uid == null) {
            throw new ForbiddenException("Token has no user id");
        }
        return users.findById(uid.longValue()).orElseThrow(() -> new ForbiddenException("User no longer exists"));
    }
}
