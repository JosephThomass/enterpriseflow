package dev.enterpriseflow.core.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Development adapter: writes the reset link to the application log instead of emailing it.
 * Replace with a real email adapter if the project ever needs one.
 */
@Component
public class LoggingNotificationSender implements NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingNotificationSender.class);

    @Override
    public void sendPasswordReset(String email, String rawToken) {
        log.info("Password reset requested for {}. Reset link: /reset-password/?token={}", email, rawToken);
    }
}
