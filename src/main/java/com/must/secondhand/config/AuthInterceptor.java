package com.must.secondhand.config;

import com.must.secondhand.common.BizException;
import com.must.secondhand.common.SessionKeys;
import com.must.secondhand.common.SessionSupport;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Instant;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Deny-by-default API authorisation (SEC-1.3). Only explicitly public reads and the two
 * authentication endpoints are reachable without a session. A banned account is dropped
 * even when it still holds a valid session.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final Set<String> PUBLIC_POST = Set.of(
            "/api/auth/login", "/api/auth/register", "/api/auth/verification-code");
    private static final Set<String> PUBLIC_GET = Set.of(
            "/api/meta", "/api/search", "/api/auth/me");
    private static final Pattern PUBLIC_LISTING = Pattern.compile("^/api/listings/\\d+$");
    private static final Pattern PUBLIC_IMAGE = Pattern.compile("^/api/images/\\d+$");
    /** A banned user must still be able to log out and clear the session. */
    private static final String LOGOUT = "/api/auth/logout";

    private final UserRepository userRepository;

    public AuthInterceptor(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!path.startsWith("/api/")) {
            return true;
        }
        String method = request.getMethod();

        HttpSession session = request.getSession(false);
        if (session != null && !LOGOUT.equals(path)) {
            Long userId = SessionSupport.userId(session);
            if (userId != null) {
                User user = userRepository.findById(userId).orElse(null);
                if (user == null) {
                    session.invalidate();
                    throw BizException.unauthorized("Please log in to continue");
                }
                if (user.isBanned()) {
                    Instant until = user.getBannedUntil();
                    boolean expired = until != null && until.isBefore(Instant.now());
                    if (!expired) {
                        session.invalidate();
                        String reason = user.getBannedReason() == null ? ""
                                : " Reason: " + user.getBannedReason();
                        throw BizException.forbidden("This account has been banned." + reason);
                    }
                }
            }
        }

        if ("POST".equals(method) && PUBLIC_POST.contains(path)) {
            return true;
        }
        if ("GET".equals(method) && (PUBLIC_GET.contains(path)
                || PUBLIC_LISTING.matcher(path).matches()
                || PUBLIC_IMAGE.matcher(path).matches())) {
            return true;
        }

        boolean loggedIn = session != null && session.getAttribute(SessionKeys.USER_ID) != null;
        if (loggedIn) {
            return true;
        }
        throw BizException.unauthorized("Please log in to continue");
    }
}
