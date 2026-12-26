package dev.enterpriseflow.core.client;

import dev.enterpriseflow.core.audit.AuditService;
import dev.enterpriseflow.core.common.ConflictException;
import dev.enterpriseflow.core.common.InvalidRequestException;
import dev.enterpriseflow.core.common.NotFoundException;
import dev.enterpriseflow.core.common.PageResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** CRUD for business clients (CLIENT-1, CLIENT-3, CLIENT-4). Delete is a soft delete that revokes all keys. */
@Service
public class ClientService {

    private final BusinessClientRepository clients;
    private final ApiCredentialRepository credentials;
    private final AuditService audit;
    private final Clock clock;

    public ClientService(BusinessClientRepository clients, ApiCredentialRepository credentials,
                         AuditService audit, Clock clock) {
        this.clients = clients;
        this.credentials = credentials;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public ClientView create(UUID actorId, ClientCommand cmd) {
        String code = cmd.code().trim().toUpperCase(Locale.ROOT);
        if (clients.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("CLIENT_CODE_TAKEN", "A client with code " + code + " already exists");
        }
        BusinessClientEntity client = new BusinessClientEntity(cmd.name().trim(), code);
        apply(client, cmd);
        clients.save(client);
        audit.recordUserAction(actorId, "CLIENT_CREATED", "CLIENT", client.getId(), "code=" + code);
        return ClientView.of(client);
    }

    @Transactional
    public ClientView update(UUID actorId, UUID id, ClientCommand cmd) {
        BusinessClientEntity client = find(id);
        if (cmd.version() != null && cmd.version() != client.getVersion()) {
            throw new ConflictException("STALE_DATA", "The client was changed by someone else. Reload and try again.");
        }
        apply(client, cmd);
        if (cmd.status() != null && cmd.status() != ClientStatus.DELETED) {
            client.changeStatus(cmd.status());
        }
        audit.recordUserAction(actorId, "CLIENT_UPDATED", "CLIENT", id, null);
        return ClientView.of(client);
    }

    @Transactional
    public void delete(UUID actorId, UUID id) {
        BusinessClientEntity client = find(id);
        Instant now = Instant.now(clock);
        client.softDelete(now);
        credentials.revokeAllForClient(id, now);
        audit.recordUserAction(actorId, "CLIENT_DELETED", "CLIENT", id, null);
    }

    @Transactional(readOnly = true)
    public ClientView get(UUID id) {
        return ClientView.of(find(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<ClientView> search(String q, ClientStatus status, Pageable pageable) {
        return PageResponse.from(clients.search(q == null ? "" : q.trim(), status, pageable), ClientView::of);
    }

    @Transactional(readOnly = true)
    public BusinessClientEntity requireActive(UUID id) {
        BusinessClientEntity client = find(id);
        if (!client.isActive()) {
            throw new InvalidRequestException("CLIENT_NOT_ACTIVE", "Client " + client.getCode() + " is " + client.getStatus());
        }
        return client;
    }

    private BusinessClientEntity find(UUID id) {
        return clients.findById(id)
                .filter(c -> c.getStatus() != ClientStatus.DELETED)
                .orElseThrow(() -> new NotFoundException("Client", id));
    }

    private static void apply(BusinessClientEntity client, ClientCommand cmd) {
        int rate = cmd.rateLimitPerMinute() == null ? 60 : cmd.rateLimitPerMinute();
        if (rate < 1 || rate > 10_000) {
            throw new InvalidRequestException("INVALID_RATE_LIMIT", "Rate limit must be between 1 and 10000", "rateLimitPerMinute");
        }
        client.update(cmd.name().trim(), blankToNull(cmd.contactEmail()), parse(cmd.permissions()),
                cmd.maxInvoiceAmount(), cmd.dailyTransactionLimit(), rate, cmd.defaultWorkflowId());
    }

    private static Set<ClientPermission> parse(Set<String> names) {
        EnumSet<ClientPermission> set = EnumSet.noneOf(ClientPermission.class);
        if (names != null) {
            for (String n : names) {
                try {
                    set.add(ClientPermission.valueOf(n.trim().toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException e) {
                    throw new InvalidRequestException("UNKNOWN_PERMISSION", "Unknown permission: " + n, "permissions");
                }
            }
        }
        return set;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
