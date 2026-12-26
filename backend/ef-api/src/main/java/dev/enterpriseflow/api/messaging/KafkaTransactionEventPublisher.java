package dev.enterpriseflow.api.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.enterpriseflow.core.outbox.TransactionEventPublisher;
import dev.enterpriseflow.core.outbox.TransactionMessage;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/** Local adapter: publishes to Kafka and waits for the broker's ack so the outbox knows it succeeded. */
@Component
@ConditionalOnProperty(name = "ef.messaging.provider", havingValue = "kafka", matchIfMissing = true)
public class KafkaTransactionEventPublisher implements TransactionEventPublisher {

    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper mapper;
    private final String topic;

    public KafkaTransactionEventPublisher(KafkaTemplate<String, String> kafka, ObjectMapper mapper,
                                          @Value("${ef.messaging.topic:invoice-processing}") String topic) {
        this.kafka = kafka;
        this.mapper = mapper;
        this.topic = topic;
    }

    @Override
    public void publish(TransactionMessage message) {
        try {
            kafka.send(topic, message.transactionId().toString(), mapper.writeValueAsString(message))
                    .get(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while publishing", e);
        } catch (Exception e) {
            throw new IllegalStateException("Kafka publish failed: " + e.getMessage(), e);
        }
    }
}
