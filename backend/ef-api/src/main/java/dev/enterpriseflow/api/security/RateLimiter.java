package dev.enterpriseflow.api.security;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Fixed-window rate limiter (SEC-3). Counters live in Redis so several API instances share them;
 * if Redis is unreachable it falls back to an in-memory counter per instance and logs a warning
 * (requirement D7) instead of failing requests.
 */
@Component
public class RateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);

    private final ObjectProvider<StringRedisTemplate> redisProvider;
    private final Clock clock;
    private final Map<String, AtomicInteger> local = new ConcurrentHashMap<>();
    private volatile long localWindow = -1;

    public RateLimiter(ObjectProvider<StringRedisTemplate> redisProvider, Clock clock) {
        this.redisProvider = redisProvider;
        this.clock = clock;
    }

    public record Decision(boolean allowed, long remaining, long retryAfterSeconds) {
    }

    /** Allows at most {@code limitPerMinute} calls per key in each calendar minute. */
    public Decision tryAcquire(String key, int limitPerMinute) {
        long epochSecond = clock.instant().getEpochSecond();
        long window = epochSecond / 60;
        long retryAfter = 60 - (epochSecond % 60);
        long count = increment("rl:" + key + ":" + window, window);
        boolean allowed = count <= limitPerMinute;
        return new Decision(allowed, Math.max(0, limitPerMinute - count), allowed ? 0 : retryAfter);
    }

    private long increment(String redisKey, long window) {
        StringRedisTemplate redis = redisProvider.getIfAvailable();
        if (redis != null) {
            try {
                Long value = redis.opsForValue().increment(redisKey);
                if (value != null && value == 1L) {
                    redis.expire(redisKey, Duration.ofSeconds(70));
                }
                if (value != null) {
                    return value;
                }
            } catch (RuntimeException e) {
                log.warn("Redis unavailable for rate limiting, using in-memory counters: {}", e.getMessage());
            }
        }
        if (window != localWindow) {
            local.clear();
            localWindow = window;
        }
        return local.computeIfAbsent(redisKey, k -> new AtomicInteger()).incrementAndGet();
    }
}
