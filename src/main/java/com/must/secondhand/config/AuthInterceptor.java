package com.must.secondhand.config;

import com.must.secondhand.common.BizException;
import com.must.secondhand.common.SessionKeys;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * Deny-by-default API authorisation (SEC-1.3). Only explicitly public reads and the two
 * authentication endpoints are reachable without a session.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final Set<String> PUBLIC_POST = Set.of(
            "/api/auth/login", "/api/auth/register", "/api/auth/verification-code");
    private static final Set<String> PUBLIC_GET = Set.of(
            "/api/meta", "/api/search", "/api/auth/me");
    private static final Pattern PUBLIC_LISTING = Pattern.compile("^/api/listings/\\d+$");

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!path.startsWith("/api/")) {
            return true;
        }
        String method = request.getMethod();
        if ("POST".equals(method) && PUBLIC_POST.contains(path)) {
            return true;
        }
        if ("GET".equals(method) && (PUBLIC_GET.contains(path) || PUBLIC_LISTING.matcher(path).matches())) {
            return true;
        }

        HttpSession session = request.getSession(false);
        boolean loggedIn = session != null && session.getAttribute(SessionKeys.USER_ID) != null;
        if (loggedIn) {
            return true;
        }
        throw BizException.unauthorized("Please log in to continue");
    }
}
