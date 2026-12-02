package webattendance.security;

import org.springframework.security.authentication.AccountStatusException;

final class LoginThrottledException extends AccountStatusException {
    private final long retryAfterSeconds;

    LoginThrottledException(long retryAfterSeconds) {
        super("Demasiados intentos de autenticación.");
        this.retryAfterSeconds = retryAfterSeconds;
    }

    long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
