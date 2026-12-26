package dev.enterpriseflow.core.ingestion;

import java.util.List;
import java.util.UUID;

/** Response bodies for single and batch submissions (202 Accepted). */
public final class SubmissionResult {

    private SubmissionResult() {
    }

    public record Accepted(UUID transactionId, UUID invoiceId, String invoiceNumber, String correlationId,
                           String status) {
    }

    public record RowError(String field, String message) {
    }

    public record Rejected(int row, String invoiceNumber, String code, List<RowError> errors) {
    }

    public record Batch(String correlationId, int received, List<AcceptedRow> accepted, List<Rejected> rejected) {
    }

    public record AcceptedRow(int row, Accepted result) {
    }
}
