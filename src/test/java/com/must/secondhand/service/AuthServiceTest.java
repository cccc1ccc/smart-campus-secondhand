package com.must.secondhand.service;

import com.must.secondhand.common.BizException;
import com.must.secondhand.dto.LoginForm;
import com.must.secondhand.dto.RegisterForm;
import com.must.secondhand.model.entity.User;
import com.must.secondhand.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private StudentVerificationService verificationService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, verificationService);
        lenient().when(verificationService.normalizeStudentEmail(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0).toString().trim().toLowerCase());
        lenient().when(verificationService.normalizeTeacherEmail(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0).toString().trim().toLowerCase());
        lenient().when(verificationService.campusEmailOf(anyString(), any()))
                .thenAnswer(invocation -> {
                    String raw = invocation.getArgument(0).toString().trim().toLowerCase();
                    if (invocation.getArgument(1) == com.must.secondhand.model.enums.UserRole.TEACHER) {
                        return raw.contains("@") ? raw : raw + StudentVerificationService.MUST_TEACHER_DOMAIN;
                    }
                    return raw + StudentVerificationService.MUST_STUDENT_DOMAIN;
                });
    }

    private RegisterForm registerForm() {
        return new RegisterForm(" Alice ", " 12400001 ", " Alice@Student.MUST.edu.mo ",
                "123456", "Secret123", "Secret123", com.must.secondhand.model.enums.UserRole.STUDENT, true);
    }

    private User user() {
        User user = new User("Alice", "12400001", "alice@student.must.edu.mo", "hash");
        user.setId(1L);
        return user;
    }

    @Test
    @DisplayName("Registration rejects different passwords before any lookup")
    void registerRejectsPasswordMismatch() {
        RegisterForm form = new RegisterForm("Alice", "12400001", "alice@student.must.edu.mo",
                "123456", "Secret123", "Secret124", com.must.secondhand.model.enums.UserRole.STUDENT, true);

        assertThatThrownBy(() -> authService.register(form))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(ex.getMessage()).isEqualTo("The two passwords do not match");
                });
        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    @DisplayName("Registration trims the student number and rejects a duplicate")
    void registerRejectsDuplicateStudentNumber() {
        RegisterForm form = registerForm();
        when(userRepository.existsByStudentNo("12400001")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(form))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(ex.getMessage()).isEqualTo("This student number is already registered");
                });
        verify(userRepository).existsByStudentNo("12400001");
        verify(userRepository, never()).existsByEmailIgnoreCase(anyString());
        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("Registration derives the campus e-mail from the student number and rejects a duplicate")
    void registerRejectsDuplicateEmail() {
        RegisterForm form = registerForm();
        when(userRepository.existsByEmailIgnoreCase("12400001@student.must.edu.mo")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(form))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(ex.getMessage()).isEqualTo("This e-mail address is already registered");
                });
        verify(userRepository).existsByStudentNo("12400001");
        verify(userRepository).existsByEmailIgnoreCase("12400001@student.must.edu.mo");
        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("Successful registration trims, lowercases, encodes and saves")
    void registerNormalizesEncodesAndSaves() {
        RegisterForm form = registerForm();
        when(passwordEncoder.encode("Secret123")).thenReturn("encoded-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Instant before = Instant.now();

        User result = authService.register(form);
        Instant after = Instant.now();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertThat(result).isSameAs(saved);
        assertThat(saved.getName()).isEqualTo("Alice");
        assertThat(saved.getStudentNo()).isEqualTo("12400001");
        assertThat(saved.getEmail()).isEqualTo("12400001@student.must.edu.mo");
        assertThat(saved.getPasswordHash()).isEqualTo("encoded-hash");
        assertThat(saved.getCreatedAt()).isAfterOrEqualTo(before).isBeforeOrEqualTo(after);
        verify(userRepository).existsByStudentNo("12400001");
        verify(userRepository).existsByEmailIgnoreCase("12400001@student.must.edu.mo");
        verify(verificationService).verifyAndConsume("12400001@student.must.edu.mo", "123456");
        verify(passwordEncoder).encode("Secret123");
    }

    @Test
    @DisplayName("Teacher registration uses @must.edu.mo without a numeric student number")
    void registerAsTeacherUsesMustFacultyEmailWithoutNumericId() {
        RegisterForm form = new RegisterForm(" Prof Li ", "",
                "Prof.Li@MUST.edu.mo", "123456", "Secret123", "Secret123",
                com.must.secondhand.model.enums.UserRole.TEACHER, true);
        when(passwordEncoder.encode("Secret123")).thenReturn("encoded-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        authService.register(form);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo("prof.li@must.edu.mo");
        assertThat(saved.getRole()).isEqualTo(com.must.secondhand.model.enums.UserRole.TEACHER);
        assertThat(saved.getStudentNo()).startsWith(AuthService.TEACHER_KEY_PREFIX).hasSizeLessThanOrEqualTo(20);
        verify(verificationService).verifyAndConsume("prof.li@must.edu.mo", "123456");
    }

    @Test
    @DisplayName("Email login trims the identifier and resets failed attempts")
    void loginWithEmail() {
        User user = user();
        user.setFailedAttempts(2);
        when(userRepository.findByEmailIgnoreCase("Alice@Student.MUST.edu.mo")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123", "hash")).thenReturn(true);
        when(userRepository.save(user)).thenReturn(user);

        User result = authService.login(new LoginForm(" Alice@Student.MUST.edu.mo ", "Secret123"));

        assertThat(result).isSameAs(user);
        assertThat(user.getFailedAttempts()).isZero();
        assertThat(user.getLockedUntil()).isNull();
        verify(userRepository).findByEmailIgnoreCase("Alice@Student.MUST.edu.mo");
        verify(userRepository, never()).findByStudentNo(anyString());
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("Student number login uses the student lookup and succeeds")
    void loginWithStudentNumber() {
        User user = user();
        user.setFailedAttempts(3);
        when(userRepository.findByStudentNo("12400001")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123", "hash")).thenReturn(true);
        when(userRepository.save(user)).thenReturn(user);

        User result = authService.login(new LoginForm(" 12400001 ", "Secret123"));

        assertThat(result).isSameAs(user);
        assertThat(user.getFailedAttempts()).isZero();
        assertThat(user.getLockedUntil()).isNull();
        verify(userRepository).findByStudentNo("12400001");
        verify(userRepository, never()).findByEmailIgnoreCase(anyString());
        verify(passwordEncoder).matches("Secret123", "hash");
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("Teacher login accepts either full @must.edu.mo email or email prefix")
    void loginTeacherWithEmailOrPrefix() {
        User teacher = new User("Prof Li", AuthService.teacherInternalKey("prof.li@must.edu.mo"),
                "prof.li@must.edu.mo", "hash");
        teacher.setId(2L);
        teacher.setRole(com.must.secondhand.model.enums.UserRole.TEACHER);
        when(userRepository.findByEmailIgnoreCase("prof.li@must.edu.mo")).thenReturn(Optional.of(teacher));
        when(passwordEncoder.matches("Secret123", "hash")).thenReturn(true);
        when(userRepository.save(teacher)).thenReturn(teacher);

        User byPrefix = authService.login(new LoginForm(" prof.li ", "Secret123"));
        User byEmail = authService.login(new LoginForm("prof.li@must.edu.mo", "Secret123"));

        assertThat(byPrefix).isSameAs(teacher);
        assertThat(byEmail).isSameAs(teacher);
    }

    @Test
    @DisplayName("Unknown credentials never invoke password matching or saving")
    void loginRejectsUnknownUser() {
        when(userRepository.findByEmailIgnoreCase("missing@student.must.edu.mo")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(
                new LoginForm(" missing@student.must.edu.mo ", "Secret123")))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    assertThat(ex.getMessage()).isEqualTo("Invalid credential");
                });
        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("The first wrong password records one failed attempt")
    void firstWrongPasswordIncrementsAttempts() {
        User user = user();
        when(userRepository.findByStudentNo("12400001")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginForm("12400001", "wrong")))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    assertThat(ex.getMessage()).isEqualTo("Invalid credential");
                });
        assertThat(user.getFailedAttempts()).isEqualTo(1);
        assertThat(user.getLockedUntil()).isNull();
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("The fourth wrong password records four attempts without locking")
    void fourthWrongPasswordDoesNotLock() {
        User user = user();
        user.setFailedAttempts(3);
        when(userRepository.findByStudentNo("12400001")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginForm("12400001", "wrong")))
                .isInstanceOfSatisfying(BizException.class, ex ->
                        assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertThat(user.getFailedAttempts()).isEqualTo(4);
        assertThat(user.getLockedUntil()).isNull();
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("The fifth wrong password resets attempts and locks for ten minutes")
    void fifthWrongPasswordLocksForTenMinutes() {
        User user = user();
        user.setFailedAttempts(4);
        when(userRepository.findByStudentNo("12400001")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);
        Instant before = Instant.now();

        assertThatThrownBy(() -> authService.login(new LoginForm("12400001", "wrong")))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
                    assertThat(ex.getMessage()).isEqualTo("Invalid credential");
                });
        Instant after = Instant.now();

        assertThat(user.getFailedAttempts()).isZero();
        assertThat(user.getLockedUntil())
                .isAfterOrEqualTo(before.plus(Duration.ofMinutes(10)))
                .isBeforeOrEqualTo(after.plus(Duration.ofMinutes(10)));
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("A locked account is rejected before password matching")
    void lockedAccountSkipsPasswordVerification() {
        User user = user();
        user.setLockedUntil(Instant.now().plus(Duration.ofMinutes(5)));
        when(userRepository.findByStudentNo("12400001")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginForm("12400001", "Secret123")))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.LOCKED);
                    assertThat(ex.getMessage()).contains("Account locked after 5 failed attempts");
                });
        verifyNoInteractions(passwordEncoder);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("An expired lock permits login and success clears all lockout state")
    void expiredLockAllowsLoginAndSuccessResetsState() {
        User user = user();
        user.setFailedAttempts(4);
        user.setLockedUntil(Instant.now().minus(Duration.ofMinutes(1)));
        when(userRepository.findByEmailIgnoreCase("alice@student.must.edu.mo")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123", "hash")).thenReturn(true);
        when(userRepository.save(user)).thenReturn(user);

        User result = authService.login(new LoginForm("alice@student.must.edu.mo", "Secret123"));

        assertThat(result).isSameAs(user);
        assertThat(user.getFailedAttempts()).isZero();
        assertThat(user.getLockedUntil()).isNull();
        verify(passwordEncoder).matches("Secret123", "hash");
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("Lock message rounds the remaining minutes upward")
    void lockMessageRoundsUpRemainingMinutes() {
        User user = user();
        user.setLockedUntil(Instant.now().plus(Duration.ofMinutes(9)).plusSeconds(30));
        when(userRepository.findByStudentNo("12400001")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginForm("12400001", "Secret123")))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.LOCKED);
                    assertThat(ex.getMessage()).contains("10 minute(s)");
                });
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("A banned account cannot log in and sees the reason")
    void bannedUserCannotLogIn() {
        User user = user();
        user.setBanned(true);
        user.setBannedReason("spam");
        when(userRepository.findByStudentNo("12400001")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Secret123", "hash")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginForm("12400001", "Secret123")))
                .isInstanceOfSatisfying(BizException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(ex.getMessage()).contains("banned").contains("spam");
                });
        verify(userRepository, never()).save(any());
    }

}
