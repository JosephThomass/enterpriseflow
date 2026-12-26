package dev.enterpriseflow.core.auth;

import dev.enterpriseflow.core.audit.AuditService;
import dev.enterpriseflow.core.common.ConflictException;
import dev.enterpriseflow.core.common.ForbiddenOperationException;
import dev.enterpriseflow.core.common.InvalidRequestException;
import dev.enterpriseflow.core.common.NotFoundException;
import dev.enterpriseflow.core.common.PageResponse;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** User registration, profile and role management (AUTH-1, AUTH-5, AUTH-6). */
@Service
public class UserService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokens;
    private final AuditService audit;

    public UserService(UserRepository users, RoleRepository roles, PasswordEncoder passwordEncoder,
                       RefreshTokenService refreshTokens, AuditService audit) {
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokens = refreshTokens;
        this.audit = audit;
    }

    /** Self-registration. New users always start as DEVELOPER; an ADMIN grants other roles. */
    @Transactional
    public UserView register(String email, String rawPassword, String fullName) {
        UserEntity user = create(email, rawPassword, fullName, List.of(RoleName.DEVELOPER));
        audit.recordUserAction(user.getId(), "USER_REGISTERED", "USER", user.getId(), null);
        return UserView.of(user);
    }

    /** Used by the demo-admin bootstrap and future admin "create user" screens. */
    @Transactional
    public UserView createWithRoles(String email, String rawPassword, String fullName, Collection<RoleName> roleNames) {
        UserEntity user = create(email, rawPassword, fullName, roleNames);
        audit.recordUserAction(null, "USER_CREATED", "USER", user.getId(), "roles=" + roleNames);
        return UserView.of(user);
    }

    private UserEntity create(String email, String rawPassword, String fullName, Collection<RoleName> roleNames) {
        String normalizedEmail = normalizeEmail(email);
        if (users.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("EMAIL_TAKEN", "An account with this email already exists");
        }
        PasswordPolicy.check(rawPassword, "password");
        UserEntity user = new UserEntity(normalizedEmail, passwordEncoder.encode(rawPassword), fullName.trim());
        user.replaceRoles(loadRoles(roleNames));
        return users.save(user);
    }

    @Transactional(readOnly = true)
    public UserView get(UUID id) {
        return UserView.of(find(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<UserView> search(String query, Pageable pageable) {
        String q = query == null ? "" : query.trim();
        return PageResponse.from(
                users.findByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCase(q, q, pageable),
                UserView::of);
    }

    @Transactional
    public UserView updateProfile(UUID userId, String fullName) {
        UserEntity user = find(userId);
        user.changeFullName(fullName.trim());
        audit.recordUserAction(userId, "PROFILE_UPDATED", "USER", userId, null);
        return UserView.of(user);
    }

    @Transactional
    public void changePassword(UUID userId, String currentPassword, String newPassword) {
        UserEntity user = find(userId);
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new InvalidRequestException("WRONG_PASSWORD", "Current password is incorrect", "currentPassword");
        }
        PasswordPolicy.check(newPassword, "newPassword");
        user.changePasswordHash(passwordEncoder.encode(newPassword));
        refreshTokens.revokeAllForUser(userId); // sign out other sessions
        audit.recordUserAction(userId, "PASSWORD_CHANGED", "USER", userId, null);
    }

    @Transactional
    public UserView assignRoles(UUID adminId, UUID userId, Set<String> roleNames) {
        if (roleNames == null || roleNames.isEmpty()) {
            throw new InvalidRequestException("ROLES_REQUIRED", "A user needs at least one role", "roles");
        }
        List<RoleName> parsed = roleNames.stream().map(UserService::parseRole).toList();
        if (adminId.equals(userId) && !parsed.contains(RoleName.ADMIN)) {
            throw new ForbiddenOperationException("CANNOT_REMOVE_OWN_ADMIN",
                    "You cannot remove your own ADMIN role");
        }
        UserEntity user = find(userId);
        Set<String> before = user.getRoleNames();
        user.replaceRoles(loadRoles(parsed));
        audit.recordUserAction(adminId, "USER_ROLES_CHANGED", "USER", userId,
                "from=" + before + " to=" + user.getRoleNames());
        return UserView.of(user);
    }

    @Transactional
    public UserView setEnabled(UUID adminId, UUID userId, boolean enabled) {
        if (adminId.equals(userId) && !enabled) {
            throw new ForbiddenOperationException("CANNOT_DISABLE_SELF", "You cannot disable your own account");
        }
        UserEntity user = find(userId);
        user.setEnabled(enabled);
        if (enabled) {
            user.unlock();
        } else {
            refreshTokens.revokeAllForUser(userId);
        }
        audit.recordUserAction(adminId, enabled ? "USER_ENABLED" : "USER_DISABLED", "USER", userId, null);
        return UserView.of(user);
    }

    @Transactional(readOnly = true)
    public long count() {
        return users.count();
    }

    private UserEntity find(UUID id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User", id));
    }

    private List<RoleEntity> loadRoles(Collection<RoleName> roleNames) {
        return roleNames.stream()
                .map(name -> roles.findByName(name.name())
                        .orElseThrow(() -> new IllegalStateException("Role missing from database: " + name)))
                .toList();
    }

    private static RoleName parseRole(String name) {
        try {
            return RoleName.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException("UNKNOWN_ROLE", "Unknown role: " + name, "roles");
        }
    }

    /** Emails are stored lower-case, so "A@x.com" and "a@x.com" are the same account. */
    static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
