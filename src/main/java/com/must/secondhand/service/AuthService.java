package com.must.secondhand.service;

import com.must.secondhand.common.BizException;
import com.must.secondhand.dto.LoginForm;
import com.must.secondhand.dto.RegisterForm;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.model.enums.UserRole;
import com.must.secondhand.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

/** Registration, login and account lockout (REQ-1.1 / REQ-1.2). */
@Service
public class AuthService {

    public static final String TEACHER_KEY_PREFIX = "T:";
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(10);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final StudentVerificationService verificationService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       StudentVerificationService verificationService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.verificationService = verificationService;
    }

    /**
     * Generates a deterministic 18-character surrogate key for teachers so the existing
     * {@code users.student_no VARCHAR(20) NOT NULL UNIQUE} column stays intact without schema churn.
     */
    public static String teacherInternalKey(String normalizedEmail) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(normalizedEmail.getBytes(StandardCharsets.UTF_8));
            return TEACHER_KEY_PREFIX + HexFormat.of().formatHex(digest).substring(0, 16);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    @Transactional
    public User register(RegisterForm form) {
        if (!form.password().equals(form.confirmPassword())) {
            throw new BizException("The two passwords do not match");
        }
        if (!Boolean.TRUE.equals(form.privacyAccepted())) {
            throw new BizException("Please read and accept the privacy notice to register");
        }
        UserRole role = form.roleOrDefault() == UserRole.TEACHER ? UserRole.TEACHER : UserRole.STUDENT;
        String storedStudentNo;
        String email;
        if (role == UserRole.TEACHER) {
            email = verificationService.normalizeTeacherEmail(form.email());
            if (userRepository.existsByEmailIgnoreCase(email)) {
                throw new BizException("This e-mail address is already registered");
            }
            storedStudentNo = teacherInternalKey(email);
        } else {
            if (form.studentNo() == null || form.studentNo().isBlank()) {
                throw new BizException("Student number is required");
            }
            storedStudentNo = form.studentNo().trim();
            email = verificationService.campusEmailOf(storedStudentNo, UserRole.STUDENT);
            if (userRepository.existsByStudentNo(storedStudentNo)) {
                throw new BizException("This student number is already registered");
            }
            if (userRepository.existsByEmailIgnoreCase(email)) {
                throw new BizException("This e-mail address is already registered");
            }
        }
        verificationService.verifyAndConsume(email, form.verificationCode());
        User user = new User(form.name().trim(), storedStudentNo, email,
                passwordEncoder.encode(form.password()));
        // Registration only offers Student or Teacher; admin rights come from the configured list.
        user.setRole(role);
        user.setCreatedAt(Instant.now());
        user.setPrivacyAcceptedAt(Instant.now());
        return userRepository.save(user);
    }

    /**
     * Verifies the credential against the stored salted hash. After five consecutive failures
     * the account is locked for ten minutes (SEC-1.4).
     */
    @Transactional
    public User login(LoginForm form) {
        String identifier = form.identifier().trim();
        Optional<User> found;
        if (identifier.contains("@")) {
            found = userRepository.findByEmailIgnoreCase(identifier);
        } else if (identifier.matches("[0-9]{6,20}")) {
            found = userRepository.findByStudentNo(identifier);
        } else {
            found = userRepository.findByEmailIgnoreCase(identifier + StudentVerificationService.MUST_TEACHER_DOMAIN)
                    .or(() -> userRepository.findByStudentNo(identifier));
        }
        User user = found.orElseThrow(() -> BizException.unauthorized("Invalid credential"));

        Instant now = Instant.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            long minutes = Math.max(1, Duration.between(now, user.getLockedUntil()).toMinutes() + 1);
            throw new BizException(HttpStatus.LOCKED,
                    "Account locked after 5 failed attempts. Try again in " + minutes + " minute(s).");
        }

        if (!passwordEncoder.matches(form.password(), user.getPasswordHash())) {
            int attempts = user.getFailedAttempts() + 1;
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                user.setFailedAttempts(0);
                user.setLockedUntil(now.plus(LOCK_DURATION));
            } else {
                user.setFailedAttempts(attempts);
            }
            userRepository.save(user);
            throw BizException.unauthorized("Invalid credential");
        }

        if (user.isBanned()) {
            boolean expired = user.getBannedUntil() != null && user.getBannedUntil().isBefore(now);
            if (!expired) {
                String reason = user.getBannedReason() == null ? "" : " Reason: " + user.getBannedReason();
                throw new BizException(HttpStatus.FORBIDDEN, "This account has been banned." + reason);
            }
            // A time-boxed ban has elapsed: restore the account on this login.
            user.setBanned(false);
            user.setBannedReason(null);
            user.setBannedAt(null);
            user.setBannedUntil(null);
        }

        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        return userRepository.save(user);
    }
}
