package com.must.secondhand.service;

/** Delivers a short-lived MUST student verification code. */
public interface VerificationSender {

    void send(String email, String code, long ttlMinutes);
}
