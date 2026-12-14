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
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Defence in depth for state-changing API calls, on top of {@code SameSite=Lax} session cookies:
 *
 * <ol>
 *   <li>the request body must be JSON (or multipart for uploads), which stops HTML forms from
 *       crossing the origin with a "simple" content type;</li>
 *   <li>when the browser sends {@code Origin}, it must match the site the request arrived at
 *       (or an explicit allow-list), which stops cross-site {@code fetch} with credentials.</li>
 * </ol>
 *
 * <p>Requests without {@code Origin}/{@code Referer} (curl, scripts) are allowed, so the REST
 * client and tests keep working; they cannot carry a victim's cookie, so they gain nothing.</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class RequestGuardFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestGuardFilter.class);
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final boolean trustProxy;
    private final List<String> allowedOrigins;

    public RequestGuardFilter(ObjectMapper objectMapper,
                              @Value("${app.security.csrf-guard.enabled:true}") boolean enabled,
                              @Value("${app.security.trust-proxy:true}") boolean trustProxy,
                              @Value("${app.security.allowed-origins:}") String allowedOrigins) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.trustProxy = trustProxy;
        this.allowedOrigins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .toList();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !enabled
                || !request.getRequestURI().startsWith("/api/")
                || SAFE_METHODS.contains(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String contentType = request.getContentType() == null
                ? "" : request.getContentType().toLowerCase();
        boolean json = contentType.startsWith("application/json");
        boolean upload = contentType.startsWith("multipart/form-data")
                && request.getRequestURI().startsWith("/api/images");

        if (!json && !upload) {
            reject(request, response, 415, "Send this request as JSON");
            return;
        }

        String origin = request.getHeader("Origin");
        if (origin != null && !origin.isBlank()) {
            if (!isSameOrigin(origin, request) && !allowedOrigins.contains(origin)) {
                reject(request, response, 403, "Request blocked: unexpected origin");
                return;
            }
        } else {
            String referer = request.getHeader("Referer");
            if (referer != null && !referer.isBlank() && !isSameOrigin(referer, request)
                    && allowedOrigins.stream().noneMatch(referer::startsWith)) {
                reject(request, response, 403, "Request blocked: unexpected origin");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private boolean isSameOrigin(String value, HttpServletRequest request) {
        String scheme = request.getScheme();
        if (trustProxy) {
            String forwarded = request.getHeader("X-Forwarded-Proto");
            if (forwarded != null && !forwarded.isBlank()) {
                scheme = forwarded.split(",")[0].trim();
            }
        }
        String expected = scheme + "://" + request.getServerName();
        int port = request.getServerPort();
        boolean defaultPort = ("https".equals(scheme) && port == 443) || ("http".equals(scheme) && port == 80);
        if (!defaultPort && port > 0) {
            expected = expected + ":" + port;
        }
        return value.equals(expected) || value.startsWith(expected + "/");
    }

    private void reject(HttpServletRequest request, HttpServletResponse response, int status,
                        String message) throws IOException {
        response.setStatus(status);
        response.setHeader("Cache-Control", "no-store");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), ApiResponse.fail(message));
        log.info("Blocked {} {} from {} ({})", request.getMethod(), request.getRequestURI(),
                request.getRemoteAddr(), message);
    }
}
