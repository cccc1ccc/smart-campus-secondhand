package com.must.secondhand.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
    }

    private RateLimitFilter filter(boolean trustProxy, long multiplier) {
        return new RateLimitFilter(objectMapper, true, trustProxy, multiplier);
    }

    private MockHttpServletRequest request(String uri, String ip) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
        request.setRemoteAddr(ip);
        return request;
    }

    @Test
    @DisplayName("The 11th login attempt from one address in a minute is throttled")
    void loginIsThrottledPerIp() throws Exception {
        RateLimitFilter filter = filter(true, 1);
        for (int i = 0; i < 10; i++) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            filter.doFilter(request("/api/auth/login", "203.0.113.7"), response, new MockFilterChain());
            assertThat(response.getStatus()).isEqualTo(200);
        }

        MockHttpServletResponse blocked = new MockHttpServletResponse();
        filter.doFilter(request("/api/auth/login", "203.0.113.7"), blocked, new MockFilterChain());

        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getHeader("Retry-After")).isNotNull();
        assertThat(blocked.getContentAsString()).contains("Too many requests");

        MockHttpServletResponse otherClient = new MockHttpServletResponse();
        filter.doFilter(request("/api/auth/login", "203.0.113.8"), otherClient, new MockFilterChain());
        assertThat(otherClient.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("Verification codes are limited to five per ten minutes")
    void verificationCodeIsThrottled() throws Exception {
        RateLimitFilter filter = filter(true, 1);
        for (int i = 0; i < 5; i++) {
            filter.doFilter(request("/api/auth/verification-code", "198.51.100.4"),
                    new MockHttpServletResponse(), new MockFilterChain());
        }
        MockHttpServletResponse blocked = new MockHttpServletResponse();
        filter.doFilter(request("/api/auth/verification-code", "198.51.100.4"),
                blocked, new MockFilterChain());
        assertThat(blocked.getStatus()).isEqualTo(429);
    }

    @Test
    @DisplayName("Behind a proxy the first X-Forwarded-For address is the client key")
    void usesForwardedClientAddress() throws Exception {
        RateLimitFilter filter = filter(true, 1);
        for (int i = 0; i < 10; i++) {
            MockHttpServletRequest request = request("/api/auth/login", "10.0.0.1");
            request.addHeader("X-Forwarded-For", "203.0.113.9, 10.0.0.1");
            filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        }
        MockHttpServletResponse sameClient = new MockHttpServletResponse();
        MockHttpServletRequest next = request("/api/auth/login", "10.0.0.1");
        next.addHeader("X-Forwarded-For", "203.0.113.9, 10.0.0.1");
        filter.doFilter(next, sameClient, new MockFilterChain());
        assertThat(sameClient.getStatus()).isEqualTo(429);

        MockHttpServletResponse otherClient = new MockHttpServletResponse();
        MockHttpServletRequest other = request("/api/auth/login", "10.0.0.1");
        other.addHeader("X-Forwarded-For", "203.0.113.10, 10.0.0.1");
        filter.doFilter(other, otherClient, new MockFilterChain());
        assertThat(otherClient.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("Reading uploaded photos is not charged to the upload quota")
    void imageReadsAreNotUploads() throws Exception {
        RateLimitFilter filter = filter(true, 1);
        for (int i = 0; i < 20; i++) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            filter.doFilter(request("/api/images", "203.0.113.30"), response, new MockFilterChain());
            assertThat(response.getStatus()).isEqualTo(200);
        }
        MockHttpServletRequest upload = request("/api/images", "203.0.113.30");
        MockHttpServletResponse blocked = new MockHttpServletResponse();
        filter.doFilter(upload, blocked, new MockFilterChain());
        assertThat(blocked.getStatus()).isEqualTo(429);

        for (int i = 0; i < 30; i++) {
            MockHttpServletRequest read = new MockHttpServletRequest("GET", "/api/images/" + (i + 1));
            read.setRemoteAddr("203.0.113.30");
            MockHttpServletResponse ok = new MockHttpServletResponse();
            filter.doFilter(read, ok, new MockFilterChain());
            assertThat(ok.getStatus()).isEqualTo(200);
        }
    }

    @Test
    @DisplayName("Login multiplier only scales the login rule and leaves other rules unchanged")
    void loginMultiplierOnlyScalesLoginRule() throws Exception {
        RateLimitFilter filter = filter(true, 2);
        for (int i = 0; i < 20; i++) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            filter.doFilter(request("/api/auth/login", "203.0.113.40"), response, new MockFilterChain());
            assertThat(response.getStatus()).isEqualTo(200);
        }
        MockHttpServletResponse loginBlocked = new MockHttpServletResponse();
        filter.doFilter(request("/api/auth/login", "203.0.113.40"), loginBlocked, new MockFilterChain());
        assertThat(loginBlocked.getStatus()).isEqualTo(429);

        for (int i = 0; i < 5; i++) {
            MockHttpServletResponse response = new MockHttpServletResponse();
            filter.doFilter(request("/api/auth/verification-code", "203.0.113.40"), response, new MockFilterChain());
            assertThat(response.getStatus()).isEqualTo(200);
        }
        MockHttpServletResponse codeBlocked = new MockHttpServletResponse();
        filter.doFilter(request("/api/auth/verification-code", "203.0.113.40"), codeBlocked, new MockFilterChain());
        assertThat(codeBlocked.getStatus()).isEqualTo(429);
    }

    @Test
    @DisplayName("Non-API paths and a disabled limiter are left alone")
    void skipsStaticAndCanBeDisabled() throws Exception {
        MockHttpServletResponse page = new MockHttpServletResponse();
        MockHttpServletRequest pageRequest = new MockHttpServletRequest("GET", "/index.html");
        filter(true, 1).doFilter(pageRequest, page, new MockFilterChain());
        assertThat(page.getStatus()).isEqualTo(200);

        RateLimitFilter disabled = new RateLimitFilter(objectMapper, false, true, 1);
        MockHttpServletResponse response = new MockHttpServletResponse();
        disabled.doFilter(request("/api/auth/login", "203.0.113.7"), response, new MockFilterChain());
        assertThat(response.getStatus()).isEqualTo(200);
    }
}
