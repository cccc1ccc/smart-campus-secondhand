package com.must.secondhand.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;

/**
 * Brevo HTTPS API delivery.
 *
 * Needed on hosts that block outbound SMTP ports: Railway drops 25, 465, 587 and 2525, which makes
 * every SMTP attempt fail with a connect timeout. The REST endpoint uses 443 and is never blocked.
 *
 * Enable with MAIL_TRANSPORT=api and provide BREVO_API_KEY.
 */
@Component
@Profile({"demo", "prod"})
@ConditionalOnProperty(name = "app.mail.transport", havingValue = "api")
public class BrevoApiVerificationSender implements VerificationSender {

    static final String ENDPOINT = "https://api.brevo.com/v3/smtp/email";

    private final RestClient client;
    private final String apiKey;
    private final String fromEmail;
    private final String fromName;

    public BrevoApiVerificationSender(RestClient.Builder builder,
                                      @Value("${app.mail.brevo.api-key:}") String apiKey,
                                      @Value("${app.verification.from}") String from) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("BREVO_API_KEY is required when MAIL_TRANSPORT=api");
        }
        this.client = builder.build();
        this.apiKey = apiKey.trim();
        this.fromEmail = emailOf(from);
        this.fromName = nameOf(from);
    }

    @Override
    public void send(String email, String code, long ttlMinutes) {
        Map<String, Object> payload = payload(email, code, ttlMinutes);
        try {
            client.post()
                    .uri(ENDPOINT)
                    .header("api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            // Keep the status and body: 401 means a bad key, 400 usually means an unverified sender.
            throw new IllegalStateException("Brevo rejected the message: " + ex.getStatusCode().value()
                    + " " + ex.getResponseBodyAsString(), ex);
        }
    }

    Map<String, Object> payload(String email, String code, long ttlMinutes) {
        return Map.of(
                "sender", Map.of("name", fromName, "email", fromEmail),
                "to", List.of(Map.of("email", email)),
                "subject", "Campus Loop verification code",
                "textContent", """
                        Your Campus Loop verification code is %s.

                        It expires in %d minutes and can be used once.
                        If you did not request this code, you can ignore this e-mail.
                        """.formatted(code, ttlMinutes));
    }

    /** Accepts both "Campus Loop <mail@x>" and a bare address. */
    static String emailOf(String value) {
        String text = value == null ? "" : value.trim();
        int open = text.indexOf('<');
        int close = text.indexOf('>');
        return open >= 0 && close > open ? text.substring(open + 1, close).trim() : text;
    }

    static String nameOf(String value) {
        String text = value == null ? "" : value.trim();
        int open = text.indexOf('<');
        String name = open > 0 ? text.substring(0, open).trim() : "";
        return name.isEmpty() ? "Campus Loop" : name;
    }
}
