package dev.enterpriseflow.core.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class CoreConfig {

    /** BCrypt, cost 12 (AUTH-8). */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    /** Injected instead of calling Instant.now() directly, so time-based logic is testable. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
