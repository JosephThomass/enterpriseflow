package dev.enterpriseflow.api.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/** Slows down password guessing: at most 20 auth requests per IP per minute (SEC-3). */
public class AuthEndpointRateLimitFilter extends OncePerRequestFilter {

    private static final int LIMIT_PER_MINUTE = 20;

    private final RateLimiter rateLimiter;

    public AuthEndpointRateLimitFilter(RateLimiter rateLimiter) {
        this.rateLimiter = rateLimiter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !request.getRequestURI().startsWith("/api/v1/auth/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        RateLimiter.Decision decision = rateLimiter.tryAcquire("auth-ip:" + request.getRemoteAddr(), LIMIT_PER_MINUTE);
        if (!decision.allowed()) {
            response.setHeader("Retry-After", String.valueOf(decision.retryAfterSeconds()));
            ProblemWriter.write(response, 429, "Too Many Requests", "RATE_LIMITED",
                    "Too many authentication attempts. Try again in a minute.");
            return;
        }
        chain.doFilter(request, response);
    }
}
