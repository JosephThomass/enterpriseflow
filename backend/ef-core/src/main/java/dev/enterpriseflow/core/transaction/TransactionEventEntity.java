package dev.enterpriseflow.core.transaction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One step in a transaction's history timeline (TXN-3). */
@Entity
@Table(name = "transaction_events")
public class TransactionEventEntity {

    @Id
    private UUID id;

    @Column(name = "transaction_id", nullable = false)
    private UUID transactionId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "from_status")
    private String fromStatus;

    @Column(name = "to_status")
    private String toStatus;

    @Column(columnDefinition = "text")
    private String details;

    private String actor;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected TransactionEventEntity() {
    }

    public TransactionEventEntity(UUID transactionId, String eventType, TransactionStatus from, TransactionStatus to,
                                  String details, String actor, Instant occurredAt) {
        this.id = UUID.randomUUID();
        this.transactionId = transactionId;
        this.eventType = eventType;
        this.fromStatus = from == null ? null : from.name();
        this.toStatus = to == null ? null : to.name();
        this.details = details;
        this.actor = actor;
        this.occurredAt = occurredAt;
    }

    public UUID getId() { return id; }
    public String getEventType() { return eventType; }
    public String getFromStatus() { return fromStatus; }
    public String getToStatus() { return toStatus; }
    public String getDetails() { return details; }
    public String getActor() { return actor; }
    public Instant getOccurredAt() { return occurredAt; }
}
