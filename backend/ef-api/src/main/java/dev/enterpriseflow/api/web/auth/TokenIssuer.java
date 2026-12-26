package dev.enterpriseflow.api.web.auth;

import dev.enterpriseflow.api.security.JwtService;
import dev.enterpriseflow.core.auth.AuthenticationFailedException;
import dev.enterpriseflow.core.auth.RefreshTokenService;
import dev.enterpriseflow.core.auth.UserService;
import dev.enterpriseflow.core.auth.UserView;
import org.springframework.stereotype.Component;

/** Builds the login/refresh response: a fresh JWT plus an opaque refresh token. */
@Component
public class TokenIssuer {

    private final JwtService jwtService;
    private final RefreshTokenService refreshTokens;
    private final UserService users;

    public TokenIssuer(JwtService jwtService, RefreshTokenService refreshTokens, UserService users) {
        this.jwtService = jwtService;
        this.refreshTokens = refreshTokens;
        this.users = users;
    }

    public AuthDtos.TokenResponse forLogin(UserView user) {
        return response(user, refreshTokens.issue(user.id()));
    }

    public AuthDtos.TokenResponse forRefresh(String rawRefreshToken) {
        RefreshTokenService.Rotation rotation = refreshTokens.rotate(rawRefreshToken);
        UserView user = users.get(rotation.userId()); // re-read: roles may have changed since login
        if (!user.enabled()) {
            refreshTokens.revokeAllForUser(user.id());
            throw new AuthenticationFailedException("ACCOUNT_DISABLED", "This account is disabled");
        }
        return response(user, rotation.newRawToken());
    }

    private AuthDtos.TokenResponse response(UserView user, String refreshToken) {
        return new AuthDtos.TokenResponse(jwtService.createAccessToken(user), refreshToken, "Bearer",
                jwtService.accessTokenTtlSeconds(), user);
    }
}
