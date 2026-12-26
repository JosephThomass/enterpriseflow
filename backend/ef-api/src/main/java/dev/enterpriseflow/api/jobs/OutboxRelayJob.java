package dev.enterpriseflow.api.jobs;

import dev.enterpriseflow.core.ingestion.IdempotencyService;
import dev.enterpriseflow.core.outbox.OutboxService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Publishes pending outbox events every second, and purges expired idempotency keys hourly. */
@Component
public class OutboxRelayJob {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelayJob.class);

    private final OutboxService outbox;
    private final IdempotencyService idempotency;

    public OutboxRelayJob(OutboxService outbox, IdempotencyService idempotency) {
        this.outbox = outbox;
        this.idempotency = idempotency;
    }

    @Scheduled(fixedDelayString = "${ef.outbox.relay-interval:1000}")
    public void relay() {
        try {
            int n;
            do {
                n = outbox.relayBatch(50);
            } while (n == 50);
        } catch (Exception e) {
            log.warn("Outbox relay run failed: {}", e.getMessage());
        }
    }

    @Scheduled(fixedDelay = 3_600_000, initialDelay = 60_000)
    public void purgeIdempotencyKeys() {
        int removed = idempotency.purgeExpired();
        if (removed > 0) {
            log.info("Purged {} expired idempotency keys", removed);
        }
    }
}
