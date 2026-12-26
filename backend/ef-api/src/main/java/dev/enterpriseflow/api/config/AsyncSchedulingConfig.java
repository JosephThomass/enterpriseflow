package dev.enterpriseflow.api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Enables @Async (usage logging) and @Scheduled (outbox relay, cleanup jobs). */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncSchedulingConfig {
}
