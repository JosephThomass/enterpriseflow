package dev.enterpriseflow.api.web.user;

import dev.enterpriseflow.api.security.AuthenticatedUser;
import dev.enterpriseflow.core.auth.UserService;
import dev.enterpriseflow.core.auth.UserView;
import dev.enterpriseflow.core.common.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    public record UpdateProfileRequest(@NotBlank @Size(max = 150) String fullName) {
    }

    public record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank @Size(min = 8, max = 72) String newPassword) {
    }

    public record UpdateRolesRequest(@NotEmpty Set<String> roles) {
    }

    public record UpdateStatusRequest(@NotNull Boolean enabled) {
    }

    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @GetMapping("/me")
    public UserView me(@AuthenticationPrincipal AuthenticatedUser me) {
        return users.get(me.id());
    }

    @PutMapping("/me")
    public UserView updateMe(@AuthenticationPrincipal AuthenticatedUser me,
                             @Valid @RequestBody UpdateProfileRequest request) {
        return users.updateProfile(me.id(), request.fullName());
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal AuthenticatedUser me,
                               @Valid @RequestBody ChangePasswordRequest request) {
        users.changePassword(me.id(), request.currentPassword(), request.newPassword());
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<UserView> list(@RequestParam(required = false) String q,
                                       @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
                                       Pageable pageable) {
        return users.search(q, pageable);
    }

    @PutMapping("/{id}/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public UserView updateRoles(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID id,
                                @Valid @RequestBody UpdateRolesRequest request) {
        return users.assignRoles(me.id(), id, request.roles());
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public UserView updateStatus(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID id,
                                 @Valid @RequestBody UpdateStatusRequest request) {
        return users.setEnabled(me.id(), id, request.enabled());
    }
}
