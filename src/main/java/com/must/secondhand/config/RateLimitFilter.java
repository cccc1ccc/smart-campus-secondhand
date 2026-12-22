package com.must.secondhand.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.must.secondhand.common.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Per-client fixed-window rate limiting for the public API, so one caller cannot brute-force
 * credentials, flood verification mail, exhaust the database with uploads, or scrape the catalogue.
 *
 * <p>The bucket key is the client IP plus the rule name. Behind Railway (and Cloudflare) the client
 * address arrives in {@code X-Forwarded-For}; see {@code docs/SECURITY_HARDENING.md} for the trust
 * assumption and its limitation. Counters live in memory, which is correct for the current
 * single-instance deployment; a horizontally scaled deployment needs a shared store.</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);
    private static final int MAX_TRACKED_KEYS = 20_000;

    /** One window: a label, how many requests it allows and over how long. */
    private record Rule(String label, int limit, Duration window) {
    }

    private record Window(long startedAt, int count) {
    }

    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final boolean trustProxy;
    private final long loginLimitMultiplier;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final AtomicLong lastSweep = new AtomicLong(System.currentTimeMillis());

    public RateLimitFilter(ObjectMapper objectMapper,
                           @Value("${app.security.rate-limit.enabled:true}") boolean enabled,
                           @Value("${app.security.trust-proxy:true}") boolean trustProxy,
                           @Value("${app.security.rate-limit.login-multiplier:1}") long loginLimitMultiplier) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.trustProxy = trustProxy;
        this.loginLimitMultiplier = Math.max(1, loginLimitMultiplier);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !enabled || !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();
        Rule rule = ruleFor(path, request.getMethod());
        String key = clientIp(request) + "|" + rule.label();
        long now = System.currentTimeMillis();
        long windowMillis = rule.window().toMillis();
        long multiplier = "login".equals(rule.label()) ? loginLimitMultiplier : 1L;
        int limit = (int) Math.min(Integer.MAX_VALUE, rule.limit() * multiplier);

        Window current = windows.compute(key, (ignored, previous) ->
                previous == null || now - previous.startedAt() >= windowMillis
                        ? new Window(now, 1)
                        : new Window(previous.startedAt(), previous.count() + 1));

        if (current.count() > limit) {
            long retryAfter = Math.max(1, (windowMillis - (now - current.startedAt())) / 1000L);
            response.setStatus(429);
            response.setHeader("Retry-After", Long.toString(retryAfter));
            response.setHeader("Cache-Control", "no-store");
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            objectMapper.writeValue(response.getWriter(),
                    ApiResponse.fail("Too many requests. Please wait " + retryAfter + " seconds."));
            log.info("Rate limit hit: {} {} from {}", rule.label(), path, clientIp(request));
            return;
        }

        sweepIfNeeded(now, windowMillis);
        chain.doFilter(request, response);
    }

    private Rule ruleFor(String path, String method) {
        if ("/api/auth/login".equals(path)) {
            return new Rule("login", 10, Duration.ofMinutes(1));
        }
        if ("/api/auth/verification-code".equals(path)) {
            return new Rule("code", 5, Duration.ofMinutes(10));
        }
        if ("/api/auth/register".equals(path)) {
            return new Rule("register", 5, Duration.ofMinutes(10));
        }
        if (path.startsWith("/api/images")) {
            if ("GET".equals(method) || "HEAD".equals(method)) {
                // Serving photos is an ordinary read: a single page can show 14 of them.
                return new Rule("image", 1200, Duration.ofMinutes(1));
            }
            return new Rule("upload", 20, Duration.ofHours(1));
        }
        if (path.startsWith("/api/admin")) {
            return new Rule("admin", 60, Duration.ofMinutes(1));
        }
        if (path.startsWith("/api/search")) {
            return new Rule("search", 180, Duration.ofMinutes(1));
        }
        if (!"GET".equals(method) && !"HEAD".equals(method)) {
            return new Rule("write", 120, Duration.ofMinutes(1));
        }
        return new Rule("read", 600, Duration.ofMinutes(1));
    }

    /** First X-Forwarded-For entry is the client when a trusted proxy sits in front. */
    String clientIp(HttpServletRequest request) {
        if (trustProxy) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                String first = forwarded.split(",")[0].trim();
                if (!first.isEmpty()) {
                    return first;
                }
            }
        }
        String remote = request.getRemoteAddr();
        return remote == null ? "unknown" : remote;
    }

    /** Keeps the map bounded: expired windows are dropped once it grows past the cap. */
    private void sweepIfNeeded(long now, long windowMillis) {
        if (windows.size() < MAX_TRACKED_KEYS) {
            return;
        }
        long previousSweep = lastSweep.get();
        if (now - previousSweep < 60_000L || !lastSweep.compareAndSet(previousSweep, now)) {
            return;
        }
        windows.entrySet().removeIf(entry -> now - entry.getValue().startedAt() >= windowMillis);
    }
}
