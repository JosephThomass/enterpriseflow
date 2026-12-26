package dev.enterpriseflow.core.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional outbox (requirement D5). {@link #enqueue} runs inside the caller's transaction, so the
 * event exists if and only if the transaction committed. {@link #relayBatch} publishes pending events.
 */
@Service
public class OutboxService {

    private static final Logger log = LoggerFactory.getLogger(OutboxService.class);
    private static final int MAX_PUBLISH_ATTEMPTS = 20;

    private final OutboxRepository repository;
    private final ObjectProvider<TransactionEventPublisher> publisher;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Clock clock;

    /** The publisher is optional so the worker (which never relays) can start without one. */
    public OutboxService(OutboxRepository repository, ObjectProvider<TransactionEventPublisher> publisher, Clock clock) {
        this.repository = repository;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(TransactionMessage message) {
        try {
            repository.save(new OutboxEventEntity(message.transactionId(), message.eventType(),
                    mapper.writeValueAsString(message), Instant.now(clock)));
        } catch (Exception e) {
            throw new IllegalStateException("Could not serialise outbox message", e);
        }
    }

    /** Publishes up to {@code batch} pending events. Returns how many were published. */
    @Transactional
    public int relayBatch(int batch) {
        TransactionEventPublisher bus = publisher.getIfAvailable();
        if (bus == null) {
            throw new IllegalStateException("No TransactionEventPublisher configured (check ef.messaging.provider)");
        }
        List<OutboxEventEntity> events = repository.lockNextBatch(batch, MAX_PUBLISH_ATTEMPTS);
        int published = 0;
        for (OutboxEventEntity event : events) {
            try {
                bus.publish(mapper.readValue(event.getPayload(), TransactionMessage.class));
                event.markPublished(Instant.now(clock));
                published++;
            } catch (Exception e) {
                log.warn("Outbox publish failed for {}: {}", event.getAggregateId(), e.getMessage());
                event.markFailed(e.getMessage());
                break; // broker is probably down; keep order and try again on the next run
            }
        }
        return published;
    }

    @Transactional(readOnly = true)
    public long pendingCount() {
        return repository.countPending();
    }

    @Transactional(readOnly = true)
    public Instant oldestPending() {
        return repository.oldestPending();
    }
}
