package dev.enterpriseflow.core.auth;

import dev.enterpriseflow.core.audit.AuditService;
import dev.enterpriseflow.core.common.InvalidRequestException;
import dev.enterpriseflow.core.common.NotFoundException;
import dev.enterpriseflow.core.common.TokenHasher;
import dev.enterpriseflow.core.notification.NotificationSender;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Forgot-password flow with single-use, expiring, hashed tokens (AUTH-7). */
@Service
public class PasswordResetService {

    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final RefreshTokenService refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final NotificationSender notifications;
    private final AuthProperties properties;
    private final AuditService audit;
    private final Clock clock;

    public PasswordResetService(UserRepository users, PasswordResetTokenRepository tokens,
                                RefreshTokenService refreshTokens, PasswordEncoder passwordEncoder,
                                NotificationSender notifications, AuthProperties properties,
                                AuditService audit, Clock clock) {
        this.users = users;
        this.tokens = tokens;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.notifications = notifications;
        this.properties = properties;
        this.audit = audit;
        this.clock = clock;
    }

    /** Always succeeds silently, so the endpoint cannot be used to discover which emails exist. */
    @Transactional
    public void request(String email) {
        users.findByEmailIgnoreCase(UserService.normalizeEmail(email)).ifPresent(user -> {
            Instant now = Instant.now(clock);
            String raw = TokenHasher.newToken();
            tokens.save(new PasswordResetTokenEntity(user.getId(), TokenHasher.sha256Hex(raw), now,
                    now.plus(properties.passwordResetTtl())));
            notifications.sendPasswordReset(user.getEmail(), raw);
            audit.recordUserAction(user.getId(), "PASSWORD_RESET_REQUESTED", "USER", user.getId(), null);
        });
    }

    @Transactional
    public void confirm(String rawToken, String newPassword) {
        Instant now = Instant.now(clock);
        PasswordResetTokenEntity token = tokens.findByTokenHash(TokenHasher.sha256Hex(rawToken))
                .filter(t -> t.isUsable(now))
                .orElseThrow(() -> new InvalidRequestException("INVALID_RESET_TOKEN",
                        "This reset link is invalid or has expired", "token"));
        PasswordPolicy.check(newPassword, "newPassword");
        UserEntity user = users.findById(token.getUserId())
                .orElseThrow(() -> new NotFoundException("User", token.getUserId()));
        user.changePasswordHash(passwordEncoder.encode(newPassword));
        user.unlock();
        token.markUsed(now);
        refreshTokens.revokeAllForUser(user.getId());
        audit.recordUserAction(user.getId(), "PASSWORD_RESET_COMPLETED", "USER", user.getId(), null);
    }
}
