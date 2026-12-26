package dev.enterpriseflow.core.outbox;

import java.util.UUID;

/** The message put on the bus. Deliberately small: the worker loads everything else from the database. */
public record TransactionMessage(UUID transactionId, String correlationId, String eventType) {

    public static final String SUBMITTED = "TRANSACTION_SUBMITTED";
}
