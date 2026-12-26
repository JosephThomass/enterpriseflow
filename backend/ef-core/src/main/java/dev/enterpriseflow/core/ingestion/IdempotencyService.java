package dev.enterpriseflow.core.ingestion;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import dev.enterpriseflow.core.common.ConflictException;
import dev.enterpriseflow.core.common.TokenHasher;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotency-Key handling: the first request runs and its response is stored for 24 h; a repeat with
 * the same key and body replays the stored response; the same key with a different body is a 409.
 */
@Service
public class IdempotencyService {

    private static final Duration TTL = Duration.ofHours(24);

    private final IdempotencyKeyRepository repository;
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final Clock clock;

    public IdempotencyService(IdempotencyKeyRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public record Replayable<T>(T body, boolean replayed) {
    }

    @Transactional
    public <T> Replayable<T> execute(UUID clientId, String key, byte[] requestBody, Class<T> type, int status,
                                     Supplier<T> action) {
        if (key == null || key.isBlank()) {
            return new Replayable<>(action.get(), false);
        }
        if (key.length() > 100) {
            throw new ConflictException("INVALID_IDEMPOTENCY_KEY", "Idempotency-Key must be at most 100 characters");
        }
        String hash = TokenHasher.sha256Hex(new String(requestBody, java.nio.charset.StandardCharsets.UTF_8));
        Instant now = Instant.now(clock);
        Optional<IdempotencyKeyEntity> existing = repository.findById(new IdempotencyKeyEntity.Key(clientId, key))
                .filter(e -> e.getExpiresAt().isAfter(now));
        if (existing.isPresent()) {
            if (!existing.get().getRequestHash().equals(hash)) {
                throw new ConflictException("IDEMPOTENCY_KEY_REUSED",
                        "This Idempotency-Key was already used with a different request body");
            }
            try {
                return new Replayable<>(mapper.readValue(existing.get().getResponseBody(), type), true);
            } catch (Exception e) {
                throw new IllegalStateException("Stored idempotent response is unreadable", e);
            }
        }
        T result = action.get();
        try {
            repository.findById(new IdempotencyKeyEntity.Key(clientId, key)).ifPresent(repository::delete);
            repository.save(new IdempotencyKeyEntity(clientId, key, hash, status, mapper.writeValueAsString(result),
                    now, now.plus(TTL)));
        } catch (Exception e) {
            throw new IllegalStateException("Could not store idempotent response", e);
        }
        return new Replayable<>(result, false);
    }

    @Transactional
    public int purgeExpired() {
        return repository.deleteExpired(Instant.now(clock));
    }
}
