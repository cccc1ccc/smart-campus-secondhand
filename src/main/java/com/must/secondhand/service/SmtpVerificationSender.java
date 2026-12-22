package com.must.secondhand.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** SMTP delivery used by public profiles. Required configuration fails fast at startup. */
@Component
@Profile({"demo", "prod"})
@ConditionalOnProperty(name = "app.mail.transport", havingValue = "smtp", matchIfMissing = true)
public class SmtpVerificationSender implements VerificationSender {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpVerificationSender(JavaMailSender mailSender,
                                  @Value("${spring.mail.host:}") String host,
                                  @Value("${app.verification.from}") String from) {
        if (host == null || host.isBlank()) {
            throw new IllegalStateException("MAIL_HOST is required when MAIL_TRANSPORT=smtp");
        }
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void send(String email, String code, long ttlMinutes) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject("Campus Loop verification code");
        message.setText("""
                Your Campus Loop verification code is %s.

                It expires in %d minutes and can be used once.
                If you did not request this code, you can ignore this e-mail.
                """.formatted(code, ttlMinutes));
        try {
            mailSender.send(message);
        } catch (MailException ex) {
            throw new IllegalStateException("Verification e-mail could not be sent", ex);
        }
    }
}
