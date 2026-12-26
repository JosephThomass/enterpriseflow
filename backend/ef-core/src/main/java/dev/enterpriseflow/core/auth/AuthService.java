package dev.enterpriseflow.core.auth;

import dev.enterpriseflow.core.audit.AuditService;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Verifies credentials, with failed-login counting and temporary lockout (AUTH-8). */
@Service
public class AuthService {

    /** A real BCrypt hash used when the email does not exist, so both paths take the same time. */
    private static final String DUMMY_HASH = "$2a$12$.ViyIl6LjInzil6Q/Cwa5uld3dK0rUTnZhp360S4bmjvljxyLfYtm";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties properties;
    private final AuditService audit;
    private final Clock clock;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, AuthProperties properties,
                       AuditService audit, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * Returns the user if the credentials are valid.
     * {@code noRollbackFor} keeps the failed-login counter and audit row when we throw.
     */
    @Transactional(noRollbackFor = AuthenticationFailedException.class)
    public UserView authenticate(String email, String rawPassword) {
        Instant now = Instant.now(clock);
        Optional<UserEntity> found = users.findByEmailIgnoreCase(UserService.normalizeEmail(email));
        if (found.isEmpty()) {
            passwordEncoder.matches(rawPassword, DUMMY_HASH); // equalise timing, avoid user enumeration
            audit.record(null, AuditService.ACTOR_SYSTEM, "LOGIN_FAILED", "USER", null, "unknown email");
            throw invalidCredentials();
        }
        UserEntity user = found.get();
        if (user.isLocked(now)) {
            audit.recordUserAction(user.getId(), "LOGIN_BLOCKED_LOCKED", "USER", user.getId(), null);
            throw new AuthenticationFailedException("ACCOUNT_LOCKED",
                    "Too many failed attempts. Try again after " + user.getLockedUntil());
        }
        if (!user.isEnabled()) {
            audit.recordUserAction(user.getId(), "LOGIN_BLOCKED_DISABLED", "USER", user.getId(), null);
            throw new AuthenticationFailedException("ACCOUNT_DISABLED", "This account is disabled");
        }
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            user.recordFailedLogin(now, properties.maxFailedLogins(), properties.lockDuration());
            audit.recordUserAction(user.getId(), "LOGIN_FAILED", "USER", user.getId(), null);
            throw invalidCredentials();
        }
        user.recordSuccessfulLogin();
        audit.recordUserAction(user.getId(), "LOGIN_SUCCEEDED", "USER", user.getId(), null);
        return UserView.of(user);
    }

    private static AuthenticationFailedException invalidCredentials() {
        return new AuthenticationFailedException("INVALID_CREDENTIALS", "Email or password is incorrect");
    }
}
