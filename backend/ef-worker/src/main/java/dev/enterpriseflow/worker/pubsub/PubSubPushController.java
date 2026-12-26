package dev.enterpriseflow.worker.pubsub;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.enterpriseflow.core.outbox.TransactionMessage;
import dev.enterpriseflow.core.processing.ProcessingService;
import dev.enterpriseflow.core.processing.TransientProcessingException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Pub/Sub push endpoints (GCP). 2xx acknowledges the message; 5xx makes Pub/Sub redeliver with the
 * subscription's exponential backoff, and after maxDeliveryAttempts it goes to the dead-letter topic,
 * whose subscription pushes to /internal/pubsub/dead-letter. Cloud Run IAM ensures only the Pub/Sub
 * service account can call these endpoints.
 */
@RestController
@ConditionalOnProperty(name = "ef.messaging.provider", havingValue = "pubsub")
public class PubSubPushController {

    private static final Logger log = LoggerFactory.getLogger(PubSubPushController.class);

    public record PushEnvelope(PushMessage message, String subscription) {
    }

    public record PushMessage(String data, Map<String, String> attributes, String messageId) {
    }

    private final ProcessingService processing;
    private final ObjectMapper mapper;

    public PubSubPushController(ProcessingService processing, ObjectMapper mapper) {
        this.processing = processing;
        this.mapper = mapper;
    }

    @PostMapping("/internal/pubsub/invoice-processing")
    public ResponseEntity<Void> process(@RequestBody PushEnvelope envelope) {
        TransactionMessage message = decode(envelope);
        if (message == null) {
            return ResponseEntity.noContent().build(); // unreadable: ack so it is not redelivered forever
        }
        try {
            processing.process(message.transactionId());
            return ResponseEntity.noContent().build();
        } catch (TransientProcessingException e) {
            return ResponseEntity.status(503).build();
        } catch (RuntimeException e) {
            log.error("Processing failed for {}", message.transactionId(), e);
            return ResponseEntity.status(500).build();
        }
    }

    @PostMapping("/internal/pubsub/dead-letter")
    public ResponseEntity<Void> deadLetter(@RequestBody PushEnvelope envelope) {
        TransactionMessage message = decode(envelope);
        if (message != null) {
            processing.markDeadLetter(message.transactionId(), "Pub/Sub delivery attempts exhausted");
        }
        return ResponseEntity.noContent().build();
    }

    private TransactionMessage decode(PushEnvelope envelope) {
        try {
            byte[] json = Base64.getDecoder().decode(envelope.message().data());
            return mapper.readValue(new String(json, StandardCharsets.UTF_8), TransactionMessage.class);
        } catch (Exception e) {
            log.error("Unreadable Pub/Sub message {}", envelope == null || envelope.message() == null ? "?"
                    : envelope.message().messageId(), e);
            return null;
        }
    }
}
