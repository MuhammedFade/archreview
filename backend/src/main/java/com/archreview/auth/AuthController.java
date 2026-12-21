package com.archreview.auth;

import com.archreview.common.ConflictException;
import com.archreview.common.UnauthorizedException;
import com.archreview.user.AppUser;
import com.archreview.user.CurrentUser;
import com.archreview.user.Role;
import com.archreview.user.UserRepository;
import com.archreview.user.UserSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;
    private final CurrentUser currentUser;

    public AuthController(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokens,
                          CurrentUser currentUser) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.currentUser = currentUser;
    }

    public record RegisterRequest(@NotBlank @Email String email,
                                  @NotBlank @Size(max = 120) String displayName,
                                  @NotBlank @Size(min = 8, max = 72) String password) {}

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    public record AuthResponse(String token, UserSummary user) {}

    /** Self-service sign-up always creates a submitter; admins promote reviewers. */
    @PostMapping("/register")
    @Transactional
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with that email already exists.");
        }
        AppUser user = users.save(new AppUser(email, req.displayName().trim(),
                passwordEncoder.encode(req.password()), Role.SUBMITTER));
        return ResponseEntity.status(HttpStatus.CREATED).body(new AuthResponse(tokens.issue(user), UserSummary.from(user)));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        AppUser user = users.findByEmailIgnoreCase(req.email().trim())
                .filter(u -> passwordEncoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new UnauthorizedException("Email or password is incorrect."));
        return new AuthResponse(tokens.issue(user), UserSummary.from(user));
    }

    @GetMapping("/me")
    public UserSummary me() {
        return UserSummary.from(currentUser.get());
    }
}
