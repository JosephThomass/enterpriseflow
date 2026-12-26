package dev.enterpriseflow.api.web.auth;

import dev.enterpriseflow.api.web.auth.AuthDtos.LoginRequest;
import dev.enterpriseflow.api.web.auth.AuthDtos.LogoutRequest;
import dev.enterpriseflow.api.web.auth.AuthDtos.PasswordResetConfirm;
import dev.enterpriseflow.api.web.auth.AuthDtos.PasswordResetRequest;
import dev.enterpriseflow.api.web.auth.AuthDtos.RefreshRequest;
import dev.enterpriseflow.api.web.auth.AuthDtos.RegisterRequest;
import dev.enterpriseflow.api.web.auth.AuthDtos.TokenResponse;
import dev.enterpriseflow.core.auth.AuthService;
import dev.enterpriseflow.core.auth.PasswordResetService;
import dev.enterpriseflow.core.auth.RefreshTokenService;
import dev.enterpriseflow.core.auth.UserService;
import dev.enterpriseflow.core.auth.UserView;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final UserService users;
    private final AuthService auth;
    private final RefreshTokenService refreshTokens;
    private final PasswordResetService passwordReset;
    private final TokenIssuer tokenIssuer;

    public AuthController(UserService users, AuthService auth, RefreshTokenService refreshTokens,
                          PasswordResetService passwordReset, TokenIssuer tokenIssuer) {
        this.users = users;
        this.auth = auth;
        this.refreshTokens = refreshTokens;
        this.passwordReset = passwordReset;
        this.tokenIssuer = tokenIssuer;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserView register(@Valid @RequestBody RegisterRequest request) {
        return users.register(request.email(), request.password(), request.fullName());
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return tokenIssuer.forLogin(auth.authenticate(request.email(), request.password()));
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return tokenIssuer.forRefresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody LogoutRequest request) {
        refreshTokens.revoke(request.refreshToken());
    }

    @PostMapping("/password-reset/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
        passwordReset.request(request.email());
    }

    @PostMapping("/password-reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmPasswordReset(@Valid @RequestBody PasswordResetConfirm request) {
        passwordReset.confirm(request.token(), request.newPassword());
    }
}
