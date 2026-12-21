package com.archreview.user;

import com.archreview.common.BadRequestException;
import com.archreview.common.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserRepository users;
    private final CurrentUser currentUser;

    public UserController(UserRepository users, CurrentUser currentUser) {
        this.users = users;
        this.currentUser = currentUser;
    }

    public record RoleChange(@NotNull Role role) {}

    @GetMapping
    public List<UserSummary> list() {
        return users.findAllByOrderByDisplayName().stream().map(UserSummary::from).toList();
    }

    @GetMapping("/reviewers")
    public List<UserSummary> reviewers() {
        return users.findByRoleInOrderByDisplayName(List.of(Role.REVIEWER, Role.ADMIN)).stream()
                .map(UserSummary::from).toList();
    }

    @PutMapping("/{id}/role")
    @Transactional
    public UserSummary changeRole(@PathVariable Long id, @Valid @RequestBody RoleChange change) {
        AppUser me = currentUser.get();
        AppUser target = users.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
        if (target.getId().equals(me.getId()) && change.role() != Role.ADMIN) {
            throw new BadRequestException("You can't remove your own admin role.");
        }
        target.setRole(change.role());
        return UserSummary.from(target);
    }
}
