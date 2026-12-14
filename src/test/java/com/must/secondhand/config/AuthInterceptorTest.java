package com.must.secondhand.config;

import com.must.secondhand.common.BizException;
import com.must.secondhand.common.SessionKeys;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthInterceptorTest {

    @Mock
    private UserRepository userRepository;

    private AuthInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new AuthInterceptor(userRepository);
        User active = new User("Active", "12400001", "active@student.must.edu.mo", "hash");
        active.setId(7L);
        lenient().when(userRepository.findById(7L)).thenReturn(Optional.of(active));
    }

    private MockHttpServletRequest request(String method, String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.setRequestURI(uri);
        return request;
    }

    @Test
    @DisplayName("Public reads, auth endpoints and listing details need no session")
    void publicRoutesAreAllowed() {
        assertThat(interceptor.preHandle(request("GET", "/api/meta"),
                new MockHttpServletResponse(), null)).isTrue();
        assertThat(interceptor.preHandle(request("GET", "/api/search"),
                new MockHttpServletResponse(), null)).isTrue();
        assertThat(interceptor.preHandle(request("GET", "/api/listings/42"),
                new MockHttpServletResponse(), null)).isTrue();
        assertThat(interceptor.preHandle(request("GET", "/api/auth/me"),
                new MockHttpServletResponse(), null)).isTrue();
        assertThat(interceptor.preHandle(request("POST", "/api/auth/login"),
                new MockHttpServletResponse(), null)).isTrue();
        assertThat(interceptor.preHandle(request("POST", "/api/auth/register"),
                new MockHttpServletResponse(), null)).isTrue();
        assertThat(interceptor.preHandle(request("POST", "/api/auth/verification-code"),
                new MockHttpServletResponse(), null)).isTrue();
    }

    @Test
    @DisplayName("New and personal GET endpoints deny anonymous access by default")
    void privateGetsAreDenied() {
        assertThatThrownBy(() -> interceptor.preHandle(request("GET", "/api/requests/1"),
                new MockHttpServletResponse(), null))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getStatus().value()).isEqualTo(401));
        assertThatThrownBy(() -> interceptor.preHandle(request("GET", "/api/notifications"),
                new MockHttpServletResponse(), null))
                .isInstanceOf(BizException.class);
        assertThatThrownBy(() -> interceptor.preHandle(request("GET", "/api/listings"),
                new MockHttpServletResponse(), null))
                .isInstanceOf(BizException.class);
    }

    @Test
    @DisplayName("A signed-in session can access protected routes")
    void sessionAllowsPrivateRoutes() {
        MockHttpServletRequest request = request("GET", "/api/my/listings");
        request.getSession(true).setAttribute(SessionKeys.USER_ID, 7L);

        assertThat(interceptor.preHandle(request, new MockHttpServletResponse(), null)).isTrue();
    }

    @Test
    @DisplayName("An application context path does not bypass the allowlist")
    void contextPathIsRemovedBeforeMatching() {
        MockHttpServletRequest request = request("GET", "/demo/api/listings/42");
        request.setContextPath("/demo");

        assertThat(interceptor.preHandle(request, new MockHttpServletResponse(), null)).isTrue();

        MockHttpServletRequest privateRequest = request("GET", "/demo/api/requests/1");
        privateRequest.setContextPath("/demo");
        assertThatThrownBy(() -> interceptor.preHandle(privateRequest, new MockHttpServletResponse(), null))
                .isInstanceOf(BizException.class);
    }
}
