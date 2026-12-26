package dev.enterpriseflow.api.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.enterpriseflow.core.outbox.TransactionEventPublisher;
import dev.enterpriseflow.core.outbox.TransactionMessage;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * GCP adapter: publishes through the Pub/Sub REST API using the Cloud Run service account's token from
 * the metadata server. No Google SDK needed, and no credentials are stored anywhere.
 */
@Component
@ConditionalOnProperty(name = "ef.messaging.provider", havingValue = "pubsub")
public class PubSubTransactionEventPublisher implements TransactionEventPublisher {

    private static final String TOKEN_URL =
            "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token";

    private final RestClient http = RestClient.create();
    private final ObjectMapper mapper;
    private final String topicPath;
    private String token;
    private Instant tokenExpiry = Instant.EPOCH;

    public PubSubTransactionEventPublisher(ObjectMapper mapper,
                                           @Value("${ef.messaging.pubsub.project-id}") String projectId,
                                           @Value("${ef.messaging.topic:invoice-processing}") String topic) {
        this.mapper = mapper;
        this.topicPath = "projects/" + projectId + "/topics/" + topic;
    }

    @Override
    public void publish(TransactionMessage message) {
        try {
            String data = Base64.getEncoder().encodeToString(
                    mapper.writeValueAsString(message).getBytes(StandardCharsets.UTF_8));
            Map<String, Object> body = Map.of("messages", List.of(Map.of(
                    "data", data,
                    "attributes", Map.of("correlationId", message.correlationId(), "eventType", message.eventType()))));
            http.post().uri("https://pubsub.googleapis.com/v1/" + topicPath + ":publish")
                    .header("Authorization", "Bearer " + accessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            throw new IllegalStateException("Pub/Sub publish failed: " + e.getMessage(), e);
        }
    }

    private synchronized String accessToken() {
        if (token == null || Instant.now().isAfter(tokenExpiry.minusSeconds(60))) {
            JsonNode json = http.get().uri(TOKEN_URL).header("Metadata-Flavor", "Google")
                    .retrieve().body(JsonNode.class);
            token = json.get("access_token").asText();
            tokenExpiry = Instant.now().plusSeconds(json.get("expires_in").asLong());
        }
        return token;
    }
}
