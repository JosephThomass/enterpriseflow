package dev.enterpriseflow.core.notification;

/** Port for outgoing notifications. v1 only logs (no paid email service, see requirement D9). */
public interface NotificationSender {

    void sendPasswordReset(String email, String rawToken);
}
