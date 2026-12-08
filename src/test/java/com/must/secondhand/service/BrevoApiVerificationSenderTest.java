package com.must.secondhand.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.http.HttpMethod.POST;

class BrevoApiVerificationSenderTest {

    private static final String FROM = "Campus Loop <java4399@gmail.com>";

    @Test
    void sendsExpectedPayloadAndApiKey() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        BrevoApiVerificationSender sender = new BrevoApiVerificationSender(builder, "test-key", FROM);

        server.expect(requestTo(BrevoApiVerificationSender.ENDPOINT))
                .andExpect(method(POST))
                .andExpect(header("api-key", "test-key"))
                .andExpect(jsonPath("$.sender.email").value("java4399@gmail.com"))
                .andExpect(jsonPath("$.sender.name").value("Campus Loop"))
                .andExpect(jsonPath("$.to[0].email").value("1240000065@student.must.edu.mo"))
                .andExpect(jsonPath("$.subject").value("Campus Loop verification code"))
                .andExpect(jsonPath("$.textContent").value(org.hamcrest.Matchers.containsString("654321")))
                .andRespond(withSuccess("{\"messageId\":\"<abc@brevo>\"}", MediaType.APPLICATION_JSON));

        sender.send("1240000065@student.must.edu.mo", "654321", 10);

        server.verify();
    }

    @Test
    void reportsStatusWhenBrevoRejectsTheMessage() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        BrevoApiVerificationSender sender = new BrevoApiVerificationSender(builder, "bad-key", FROM);

        server.expect(requestTo(BrevoApiVerificationSender.ENDPOINT))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"message\":\"Key not found\"}"));

        assertThatThrownBy(() -> sender.send("a@student.must.edu.mo", "111111", 10))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("401")
                .hasMessageContaining("Key not found");
    }

    @Test
    void refusesToStartWithoutApiKey() {
        assertThatThrownBy(() -> new BrevoApiVerificationSender(RestClient.builder(), "  ", FROM))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BREVO_API_KEY");
    }

    @Test
    void parsesSenderWithAndWithoutDisplayName() {
        assertThat(BrevoApiVerificationSender.emailOf(FROM)).isEqualTo("java4399@gmail.com");
        assertThat(BrevoApiVerificationSender.nameOf(FROM)).isEqualTo("Campus Loop");
        assertThat(BrevoApiVerificationSender.emailOf("java4399@gmail.com")).isEqualTo("java4399@gmail.com");
        assertThat(BrevoApiVerificationSender.nameOf("java4399@gmail.com")).isEqualTo("Campus Loop");
    }

    @Test
    void payloadKeepsBodyShortAndSingleUse() {
        BrevoApiVerificationSender sender = new BrevoApiVerificationSender(RestClient.builder(), "k", FROM);

        Map<String, Object> payload = sender.payload("s@student.must.edu.mo", "000042", 10);

        assertThat(payload.get("textContent").toString())
                .contains("000042")
                .contains("10 minutes")
                .contains("can be used once");
    }
}
