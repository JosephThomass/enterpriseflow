package dev.enterpriseflow.core.auth;

import dev.enterpriseflow.core.common.DomainException;

/** Login or token refresh failed. Codes: INVALID_CREDENTIALS, ACCOUNT_LOCKED, ACCOUNT_DISABLED, INVALID_TOKEN. */
public class AuthenticationFailedException extends DomainException {

    public AuthenticationFailedException(String code, String message) {
        super(code, message);
    }
}
