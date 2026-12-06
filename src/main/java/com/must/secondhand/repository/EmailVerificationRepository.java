package com.must.secondhand.repository;

import com.must.secondhand.model.entity.EmailVerification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface EmailVerificationRepository extends JpaRepository<EmailVerification, Long> {

    Optional<EmailVerification> findTopByEmailIgnoreCaseOrderByCreatedAtDesc(String email);

    Optional<EmailVerification> findTopByEmailIgnoreCaseAndConsumedFalseOrderByCreatedAtDesc(String email);

    long countByEmailIgnoreCaseAndCreatedAtAfter(String email, Instant since);
}
