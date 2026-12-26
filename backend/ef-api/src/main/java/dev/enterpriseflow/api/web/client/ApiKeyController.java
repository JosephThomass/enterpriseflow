package dev.enterpriseflow.api.web.client;

import dev.enterpriseflow.api.security.AuthenticatedUser;
import dev.enterpriseflow.core.client.ApiKeyService;
import dev.enterpriseflow.core.client.ApiKeyView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ApiKeyController {

    public record CreateKeyRequest(@NotBlank @Size(max = 100) String name, @Future Instant expiresAt) {
    }

    private final ApiKeyService apiKeys;

    public ApiKeyController(ApiKeyService apiKeys) {
        this.apiKeys = apiKeys;
    }

    @PostMapping("/api/v1/clients/{clientId}/api-keys")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ApiKeyService.IssuedKey create(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID clientId,
                                          @Valid @RequestBody CreateKeyRequest request) {
        return apiKeys.issue(me.id(), clientId, request.name(), request.expiresAt());
    }

    @GetMapping("/api/v1/clients/{clientId}/api-keys")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','DEVELOPER')")
    public List<ApiKeyView> list(@PathVariable UUID clientId) {
        return apiKeys.list(clientId);
    }

    @DeleteMapping("/api/v1/api-keys/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public void revoke(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID id) {
        apiKeys.revoke(me.id(), id);
    }

    @PostMapping("/api/v1/api-keys/{id}/regenerate")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ApiKeyService.IssuedKey regenerate(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID id) {
        return apiKeys.regenerate(me.id(), id);
    }
}
