package dev.enterpriseflow.worker.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.enterpriseflow.core.outbox.TransactionMessage;
import dev.enterpriseflow.core.processing.ProcessingService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Consumes processing events locally. Exceptions trigger the DefaultErrorHandler's retries. */
@Component
@ConditionalOnProperty(name = "ef.messaging.provider", havingValue = "kafka", matchIfMissing = true)
public class InvoiceProcessingListener {

    private final ProcessingService processing;
    private final ObjectMapper mapper;

    public InvoiceProcessingListener(ProcessingService processing, ObjectMapper mapper) {
        this.processing = processing;
        this.mapper = mapper;
    }

    @KafkaListener(topics = "${ef.messaging.topic:invoice-processing}", groupId = "ef-worker")
    public void onMessage(ConsumerRecord<String, String> record) throws Exception {
        TransactionMessage message = mapper.readValue(record.value(), TransactionMessage.class);
        MDC.put("correlationId", message.correlationId());
        try {
            processing.process(message.transactionId());
        } finally {
            MDC.remove("correlationId");
        }
    }

    @KafkaListener(topics = "${ef.messaging.topic:invoice-processing}.DLT", groupId = "ef-worker-dlt")
    public void onDeadLetter(ConsumerRecord<String, String> record) throws Exception {
        TransactionMessage message = mapper.readValue(record.value(), TransactionMessage.class);
        processing.markDeadLetter(message.transactionId(), "Kafka delivery retries exhausted");
    }
}
