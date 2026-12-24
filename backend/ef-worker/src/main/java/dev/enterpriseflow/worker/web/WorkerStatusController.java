package dev.enterpriseflow.worker.web;

import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Placeholder endpoint so the worker is visibly running.
 * The Kafka listener / Pub/Sub push endpoint is added in the async-processing exercise.
 */
@RestController
public class WorkerStatusController {

    @GetMapping("/internal/status")
    public WorkerStatus status() {
        return new WorkerStatus("ef-worker", "UP", Instant.now());
    }

    public record WorkerStatus(String service, String status, Instant serverTime) {
    }
}
