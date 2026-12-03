package com.must.secondhand.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Local development delivery: the code is printed to the application console. */
@Component
@Profile("!demo & !prod")
public class LoggingVerificationSender implements VerificationSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingVerificationSender.class);

    @Override
    public void send(String email, String code, long ttlMinutes) {
        log.info("MUST verification code for {}: {} (valid for {} minutes)", email, code, ttlMinutes);
    }
}
