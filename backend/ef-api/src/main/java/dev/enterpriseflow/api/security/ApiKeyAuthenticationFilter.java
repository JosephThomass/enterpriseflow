package dev.enterpriseflow.api.security;

import dev.enterpriseflow.core.client.ApiUsageService;
import dev.enterpriseflow.core.client.ApiKeyService;
import dev.enterpriseflow.core.client.AuthenticatedClientView;
import dev.enterpriseflow.core.common.RequestContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.MDC;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates client systems by "X-API-Key". Valid keys get authorities = the client's permissions
 * plus ROLE_CLIENT, are rate-limited per client, and every request is logged for usage statistics.
 */
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-API-Key";

    private final ApiKeyService apiKeys;
    private final ApiUsageService usage;
    private final RateLimiter rateLimiter;

    public ApiKeyAuthenticationFilter(ApiKeyService apiKeys, ApiUsageService usage, RateLimiter rateLimiter) {
        this.apiKeys = apiKeys;
        this.usage = usage;
        this.rateLimiter = rateLimiter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String rawKey = request.getHeader(HEADER);
        if (rawKey == null || rawKey.isBlank()) {
            chain.doFilter(request, response);
            return;
        }
        Optional<AuthenticatedClientView> found = apiKeys.authenticate(rawKey.trim());
        if (found.isEmpty()) {
            ProblemWriter.write(response, 401, "Unauthorized", "INVALID_API_KEY", "API key is invalid, revoked or expired");
            return;
        }
        AuthenticatedClientView client = found.get();
        long start = System.nanoTime();

        RateLimiter.Decision decision = rateLimiter.tryAcquire("client:" + client.clientId(), client.rateLimitPerMinute());
        response.setHeader("X-RateLimit-Remaining", String.valueOf(decision.remaining()));
        if (!decision.allowed()) {
            response.setHeader("Retry-After", String.valueOf(decision.retryAfterSeconds()));
            ProblemWriter.write(response, 429, "Too Many Requests", "RATE_LIMITED",
                    "Rate limit of " + client.rateLimitPerMinute() + " requests per minute exceeded");
            record(request, response, client, start);
            return;
        }

        Set<String> permissions = client.permissions().stream().map(Enum::name).collect(Collectors.toSet());
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_CLIENT"));
        permissions.forEach(p -> authorities.add(new SimpleGrantedAuthority(p)));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new AuthenticatedClient(client.clientId(), client.credentialId(), client.clientCode(), permissions),
                null, authorities));
        MDC.put("clientId", client.clientId().toString());
        try {
            chain.doFilter(request, response);
        } finally {
            record(request, response, client, start);
            MDC.remove("clientId");
        }
    }

    private void record(HttpServletRequest request, HttpServletResponse response, AuthenticatedClientView client,
                        long startNanos) {
        int latencyMs = (int) ((System.nanoTime() - startNanos) / 1_000_000);
        usage.record(client.clientId(), client.credentialId(), request.getMethod(), request.getRequestURI(),
                response.getStatus(), latencyMs, MDC.get(RequestContext.CORRELATION_ID));
    }
}
