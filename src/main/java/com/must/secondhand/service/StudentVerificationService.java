package com.must.secondhand.service;

import com.must.secondhand.common.BizException;
import com.must.secondhand.model.entity.EmailVerification;
import com.must.secondhand.model.enums.UserRole;
import com.must.secondhand.repository.EmailVerificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

/**
 * MUST student verification. A code is sent only to the official student domain, stored as a
 * salted hash, expires quickly, is single-use and limits both resend frequency and attempts.
 */
@Service
public class StudentVerificationService {

    public static final String MUST_STUDENT_DOMAIN = "@student.must.edu.mo";
    public static final String MUST_TEACHER_DOMAIN = "@must.edu.mo";
    private static final String TEACHER_LOCAL_PART_PATTERN = "[a-z0-9][a-z0-9._-]{0,63}";
    private static final Logger log = LoggerFactory.getLogger(StudentVerificationService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmailVerificationRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final VerificationSender sender;
    private final long ttlSeconds;
    private final long resendCooldownSeconds;
    private final int dailyLimit;
    private final int maxAttempts;

    public StudentVerificationService(EmailVerificationRepository repository,
                                      PasswordEncoder passwordEncoder,
                                      VerificationSender sender,
                                      @Value("${app.verification.ttl-seconds:600}") long ttlSeconds,
                                      @Value("${app.verification.resend-cooldown-seconds:60}") long resendCooldownSeconds,
                                      @Value("${app.verification.daily-limit:5}") int dailyLimit,
                                      @Value("${app.verification.max-attempts:5}") int maxAttempts) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.sender = sender;
        this.ttlSeconds = ttlSeconds;
        this.resendCooldownSeconds = resendCooldownSeconds;
        this.dailyLimit = dailyLimit;
        this.maxAttempts = maxAttempts;
    }

    /**
     * Builds the campus address from a student number: {@code 1240016186} becomes
     * {@code 1240016186@student.must.edu.mo}. Registration takes the number as the single source
     * of truth, so a tampered form cannot hand a student someone else's mailbox.
     */
    public String campusEmailOf(String studentNo) {
        return campusEmailOf(studentNo, UserRole.STUDENT);
    }

    /**
     * Builds the campus address for the chosen role: {@code 1240016186} becomes
     * {@code 1240016186@student.must.edu.mo} for a student, while teachers enter an
     * e-mail prefix or full {@code @must.edu.mo} address.
     */
    public String campusEmailOf(String input, UserRole role) {
        if (role == UserRole.TEACHER) {
            String trimmed = input == null ? "" : input.trim().toLowerCase(Locale.ROOT);
            if (trimmed.contains("@")) {
                return normalizeTeacherEmail(trimmed);
            }
            if (!trimmed.matches(TEACHER_LOCAL_PART_PATTERN)) {
                throw new BizException("Enter a valid MUST teacher e-mail prefix or address ending in "
                        + MUST_TEACHER_DOMAIN);
            }
            return trimmed + MUST_TEACHER_DOMAIN;
        }
        String digits = input == null ? "" : input.trim();
        if (!digits.matches("[0-9]{6,20}")) {
            throw new BizException("Student number must be 6-20 digits");
        }
        return digits + MUST_STUDENT_DOMAIN;
    }

    /** Validates and normalizes a MUST faculty e-mail ending strictly in {@code @must.edu.mo}. */
    public String normalizeTeacherEmail(String rawEmail) {
        String email = rawEmail == null ? "" : rawEmail.trim().toLowerCase(Locale.ROOT);
        int at = email.lastIndexOf('@');
        String domain = at <= 0 ? "" : email.substring(at);
        if (at <= 0 || !domain.equals(MUST_TEACHER_DOMAIN) || email.length() > 120) {
            throw new BizException("Use your MUST teacher e-mail ending in " + MUST_TEACHER_DOMAIN);
        }
        String localPart = email.substring(0, at);
        if (!localPart.matches(TEACHER_LOCAL_PART_PATTERN)) {
            throw new BizException("Use your MUST teacher e-mail ending in " + MUST_TEACHER_DOMAIN);
        }
        return email;
    }

    /** Accepts either campus domain so student and teacher accounts both verify. */
    public String normalizeStudentEmail(String rawEmail) {
        String email = rawEmail == null ? "" : rawEmail.trim().toLowerCase(Locale.ROOT);
        int at = email.lastIndexOf('@');
        String domain = at <= 0 ? "" : email.substring(at);
        if (at <= 0 || !(domain.equals(MUST_STUDENT_DOMAIN) || domain.equals(MUST_TEACHER_DOMAIN))
                || email.length() > 120) {
            throw new BizException("Use your MUST campus e-mail ending in "
                    + MUST_STUDENT_DOMAIN + " or " + MUST_TEACHER_DOMAIN);
        }
        String localPart = email.substring(0, at);
        if (!localPart.matches("[a-z0-9._%+-]{1,64}")) {
            throw new BizException("MUST campus e-mail format is invalid");
        }
        return email;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = BizException.class)
    public void requestCode(String rawEmail) {
        String email = normalizeStudentEmail(rawEmail);
        Instant now = Instant.now();

        Optional<EmailVerification> latest = repository.findTopByEmailIgnoreCaseOrderByCreatedAtDesc(email);
        if (latest.isPresent() && latest.get().getCreatedAt().isAfter(now.minusSeconds(resendCooldownSeconds))) {
            throw new BizException(HttpStatus.TOO_MANY_REQUESTS,
                    "Please wait a minute before requesting another code");
        }
        if (repository.countByEmailIgnoreCaseAndCreatedAtAfter(email, now.minusSeconds(86_400)) >= dailyLimit) {
            throw new BizException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many verification codes requested today. Try again tomorrow.");
        }

        repository.findTopByEmailIgnoreCaseAndConsumedFalseOrderByCreatedAtDesc(email).ifPresent(old -> {
            old.setConsumed(true);
            repository.save(old);
        });

        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        EmailVerification verification = new EmailVerification();
        verification.setEmail(email);
        verification.setCodeHash(passwordEncoder.encode(code));
        verification.setCreatedAt(now);
        verification.setExpiresAt(now.plusSeconds(ttlSeconds));
        verification.setAttempts(0);
        verification.setConsumed(false);
        verification = repository.save(verification);

        try {
            sender.send(email, code, Math.max(1, ttlSeconds / 60));
        } catch (RuntimeException ex) {
            repository.delete(verification);
            log.error("Could not send a verification code to {}", email, ex);
            throw new BizException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Verification e-mail is temporarily unavailable");
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = BizException.class)
    public void verifyAndConsume(String rawEmail, String code) {
        String email = normalizeStudentEmail(rawEmail);
        if (code == null || !code.matches("^[0-9]{6}$")) {
            throw new BizException("Verification code is invalid or expired");
        }

        EmailVerification verification = repository
                .findTopByEmailIgnoreCaseAndConsumedFalseOrderByCreatedAtDesc(email)
                .orElseThrow(() -> new BizException("Verification code is invalid or expired"));

        Instant now = Instant.now();
        if (verification.getExpiresAt().isBefore(now) || verification.getAttempts() >= maxAttempts) {
            throw new BizException("Verification code is invalid or expired");
        }
        if (!passwordEncoder.matches(code, verification.getCodeHash())) {
            verification.setAttempts(verification.getAttempts() + 1);
            repository.save(verification);
            throw new BizException("Verification code is incorrect");
        }

        verification.setConsumed(true);
        repository.save(verification);
    }
}
