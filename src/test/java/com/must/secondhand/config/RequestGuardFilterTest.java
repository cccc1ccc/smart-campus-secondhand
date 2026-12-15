package com.must.secondhand.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class RequestGuardFilterTest {

    private RequestGuardFilter filter;

    @BeforeEach
    void setUp() {
        filter = new RequestGuardFilter(new ObjectMapper(), true, true, "https://app.example.test");
    }

    private MockHttpServletRequest request(String method, String uri, String contentType) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.setScheme("https");
        request.setServerName("campus.example.test");
        request.setServerPort(443);
        request.addHeader("X-Forwarded-Proto", "https");
        if (contentType != null) {
            request.setContentType(contentType);
        }
        return request;
    }

    private MockHttpServletRequest post(String uri, String contentType) {
        return request("POST", uri, contentType);
    }

    @Test
    @DisplayName("A JSON body from the same origin is accepted")
    void sameOriginJsonPasses() throws Exception {
        MockHttpServletRequest request = post("/api/auth/login", "application/json");
        request.addHeader("Origin", "https://campus.example.test");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("A form post is refused, so an HTML form cannot forge a state change")
    void formBodyIsRefused() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(post("/api/favorites/1", "application/x-www-form-urlencoded"), response,
                new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(415);
        assertThat(response.getContentAsString()).contains("JSON");
    }

    @Test
    @DisplayName("A cross-site origin is refused even with JSON")
    void crossOriginIsRefused() throws Exception {
        MockHttpServletRequest request = post("/api/listings", "application/json");
        request.addHeader("Origin", "https://evil.example");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("unexpected origin");
    }

    @Test
    @DisplayName("An explicitly allowed origin is accepted")
    void allowedOriginPasses() throws Exception {
        MockHttpServletRequest request = post("/api/listings", "application/json");
        request.addHeader("Origin", "https://app.example.test");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("Multipart uploads are allowed on the image endpoint only")
    void multipartOnlyForUploads() throws Exception {
        MockHttpServletRequest upload = post("/api/images", "multipart/form-data; boundary=x");
        MockHttpServletResponse uploadResponse = new MockHttpServletResponse();
        filter.doFilter(upload, uploadResponse, new MockFilterChain());
        assertThat(uploadResponse.getStatus()).isEqualTo(200);

        MockHttpServletResponse other = new MockHttpServletResponse();
        filter.doFilter(post("/api/listings", "multipart/form-data; boundary=x"), other,
                new MockFilterChain());
        assertThat(other.getStatus()).isEqualTo(415);
    }

    @Test
    @DisplayName("Safe methods and client requests without Origin are unaffected")
    void safeMethodsAndScriptsPass() throws Exception {
        MockHttpServletRequest get = new MockHttpServletRequest("GET", "/api/search");
        MockHttpServletResponse getResponse = new MockHttpServletResponse();
        filter.doFilter(get, getResponse, new MockFilterChain());
        assertThat(getResponse.getStatus()).isEqualTo(200);

        MockHttpServletResponse scriptResponse = new MockHttpServletResponse();
        filter.doFilter(post("/api/listings", "application/json"), scriptResponse, new MockFilterChain());
        assertThat(scriptResponse.getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("Bodyless writes pass when marked as JSON and fail with 415 otherwise")
    void bodylessWriteRequiresJsonContentType() throws Exception {
        MockHttpServletRequest jsonPost = post("/api/requests/1/close", "application/json");
        jsonPost.addHeader("Origin", "https://campus.example.test");
        MockHttpServletResponse jsonPostResponse = new MockHttpServletResponse();
        filter.doFilter(jsonPost, jsonPostResponse, new MockFilterChain());
        assertThat(jsonPostResponse.getStatus()).isEqualTo(200);

        MockHttpServletRequest jsonDelete = request("DELETE", "/api/favorites/1", "application/json");
        jsonDelete.addHeader("Origin", "https://campus.example.test");
        MockHttpServletResponse jsonDeleteResponse = new MockHttpServletResponse();
        filter.doFilter(jsonDelete, jsonDeleteResponse, new MockFilterChain());
        assertThat(jsonDeleteResponse.getStatus()).isEqualTo(200);

        MockHttpServletRequest rawPost = post("/api/requests/1/close", null);
        rawPost.addHeader("Origin", "https://campus.example.test");
        MockHttpServletResponse rawPostResponse = new MockHttpServletResponse();
        filter.doFilter(rawPost, rawPostResponse, new MockFilterChain());
        assertThat(rawPostResponse.getStatus()).isEqualTo(415);
        assertThat(rawPostResponse.getContentAsString()).contains("JSON");

        MockHttpServletRequest rawDelete = request("DELETE", "/api/favorites/1", null);
        rawDelete.addHeader("Origin", "https://campus.example.test");
        MockHttpServletResponse rawDeleteResponse = new MockHttpServletResponse();
        filter.doFilter(rawDelete, rawDeleteResponse, new MockFilterChain());
        assertThat(rawDeleteResponse.getStatus()).isEqualTo(415);
        assertThat(rawDeleteResponse.getContentAsString()).contains("JSON");
    }
}
