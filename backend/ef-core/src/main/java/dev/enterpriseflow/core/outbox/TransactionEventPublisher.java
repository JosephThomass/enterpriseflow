package dev.enterpriseflow.core.outbox;

/**
 * Messaging port (requirement D2). Adapters: Kafka (local) and Google Cloud Pub/Sub (deployed).
 * Implementations must throw if the broker did not accept the message.
 */
public interface TransactionEventPublisher {

    void publish(TransactionMessage message);
}
