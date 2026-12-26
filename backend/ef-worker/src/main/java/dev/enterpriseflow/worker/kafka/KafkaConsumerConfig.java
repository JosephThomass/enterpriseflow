package dev.enterpriseflow.worker.kafka;

import dev.enterpriseflow.core.processing.ProcessingProperties;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

/**
 * Local equivalent of Pub/Sub's retry policy + dead-letter topic: failed records are retried with
 * exponential backoff, then published to "&lt;topic&gt;.DLT". The record offset is committed only after
 * the listener returns, so a crash mid-processing means redelivery (at-least-once), which the
 * ProcessingService claim makes safe.
 */
@Configuration
@ConditionalOnProperty(name = "ef.messaging.provider", havingValue = "kafka", matchIfMissing = true)
public class KafkaConsumerConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaConsumerConfig.class);

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<Object, Object> template, ProcessingProperties props) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(template,
                (record, ex) -> new TopicPartition(record.topic() + ".DLT", -1));
        // One more broker retry than the app's budget, so the app normally decides when to dead-letter.
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(props.maxRetries() + 1);
        backOff.setInitialInterval(props.initialBackoff().toMillis());
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(Math.min(props.maxBackoff().toMillis(), 60_000));
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        handler.setRetryListeners((record, ex, attempt) ->
                log.warn("Delivery attempt {} failed for key {}: {}", attempt, record.key(), ex.getMessage()));
        return handler;
    }
}
