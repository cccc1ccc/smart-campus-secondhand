package com.must.secondhand.common;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private final MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/api/listings/7");

    @Test
    @DisplayName("A concurrent update conflict is answered with 409 instead of 500")
    void optimisticConflictBecomes409() {
        ResponseEntity<ApiResponse<Void>> response =
                handler.handleConflict(new OptimisticLockingFailureException("stale"), request);

        assertThat(response.getStatusCode().value()).isEqualTo(409);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().message()).contains("Another request changed this data");
    }

    @Test
    @DisplayName("A unique-constraint race is answered with 409 instead of 500")
    void duplicateKeyBecomes409() {
        ResponseEntity<ApiResponse<Void>> response =
                handler.handleDuplicate(new DataIntegrityViolationException("duplicate"), request);

        assertThat(response.getStatusCode().value()).isEqualTo(409);
        assertThat(response.getBody().message()).contains("conflicts");
    }

    @Test
    @DisplayName("A non-unique integrity violation is answered with 400 instead of 409")
    void nonUniqueIntegrityErrorBecomes400() {
        ResponseEntity<ApiResponse<Void>> response =
                handler.handleDuplicate(
                        new DataIntegrityViolationException("Data too long for column 'title'"), request);

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody().success()).isFalse();
        assertThat(response.getBody().message()).contains("Invalid data");
    }
}
