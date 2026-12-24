package dev.enterpriseflow.api.web;

import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Minimal public endpoint the dashboard uses to show that the API is reachable. */
@RestController
@RequestMapping("/api/v1/system")
public class SystemController {

    private final String applicationName;

    public SystemController(@Value("${spring.application.name}") String applicationName) {
        this.applicationName = applicationName;
    }

    @GetMapping("/info")
    public SystemInfo info() {
        return new SystemInfo(applicationName, "UP", Instant.now());
    }

    public record SystemInfo(String service, String status, Instant serverTime) {
    }
}
