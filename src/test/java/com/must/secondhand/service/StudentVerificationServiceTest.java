package com.must.secondhand.service;

import com.must.secondhand.common.BizException;
import com.must.secondhand.model.entity.EmailVerification;
import com.must.secondhand.repository.EmailVerificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentVerificationServiceTest {

    @Mock
    private EmailVerificationRepository repository;
    @Mock
    private VerificationSender sender;

    private BCryptPasswordEncoder encoder;
    private StudentVerificationService service;

    @BeforeEach
    void setUp() {
        encoder = new BCryptPasswordEncoder(4);
        service = new StudentVerificationService(repository, encoder, sender, 600, 60, 5, 5);
    }

    @Test
    @DisplayName("Only the official MUST student domain is accepted")
    void onlyMustStudentEmailIsAccepted() {
        assertThat(service.normalizeStudentEmail(" Student@Student.MUST.edu.mo "))
                .isEqualTo("student@student.must.edu.mo");
        assertThatThrownBy(() -> service.normalizeStudentEmail("student@gmail.com"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getMessage()).contains("@student.must.edu.mo"));
        assertThatThrownBy(() -> service.normalizeStudentEmail("student@student.must.edu.mo.evil.test"))
                .isInstanceOf(BizException.class);
        assertThatThrownBy(() -> service.normalizeStudentEmail("@student.must.edu.mo"))
                .isInstanceOf(BizException.class);
        assertThatThrownBy(() -> service.normalizeStudentEmail(
                "student\nbcc: victim@student.must.edu.mo@student.must.edu.mo"))
                .isInstanceOf(BizException.class);
    }

    @Test
    @DisplayName("Teacher campus addresses use the @must.edu.mo domain without digits-only restriction")
    void teacherEmailUsesMustFacultyDomain() {
        assertThat(service.campusEmailOf(" ZhangSan ", com.must.secondhand.model.enums.UserRole.TEACHER))
                .isEqualTo("zhangsan@must.edu.mo");
        assertThat(service.campusEmailOf(" prof.li@MUST.edu.mo ", com.must.secondhand.model.enums.UserRole.TEACHER))
                .isEqualTo("prof.li@must.edu.mo");
        assertThat(service.normalizeTeacherEmail(" Prof.Li@MUST.edu.mo "))
                .isEqualTo("prof.li@must.edu.mo");
        assertThat(service.normalizeStudentEmail(" Teacher@MUST.edu.mo "))
                .isEqualTo("teacher@must.edu.mo");
        assertThat(service.campusEmailOf("1240016186", com.must.secondhand.model.enums.UserRole.STUDENT))
                .isEqualTo("1240016186@student.must.edu.mo");

        assertThatThrownBy(() -> service.normalizeTeacherEmail("1240016186@student.must.edu.mo"))
                .isInstanceOf(BizException.class);
        assertThatThrownBy(() -> service.normalizeStudentEmail("1240016186@teacher.must.edu.mo"))
                .isInstanceOf(BizException.class);
        assertThatThrownBy(() -> service.normalizeStudentEmail("teacher@not-must.com"))
                .isInstanceOf(BizException.class);
    }

    @Test
    @DisplayName("A student number is completed into the campus address")
    void studentNumberBecomesCampusEmail() {
        assertThat(service.campusEmailOf(" 1240016186 "))
                .isEqualTo("1240016186@student.must.edu.mo");
        assertThatThrownBy(() -> service.campusEmailOf("abc"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getMessage()).contains("6-20 digits"));
        assertThatThrownBy(() -> service.campusEmailOf("12345"))
                .isInstanceOf(BizException.class);
        assertThatThrownBy(() -> service.campusEmailOf(null))
                .isInstanceOf(BizException.class);
    }

    @Test
    @DisplayName("A six-digit code is sent and stored only as a hash")
    void codeIsSentAndHashed() {
        when(repository.findTopByEmailIgnoreCaseOrderByCreatedAtDesc(anyString()))
                .thenReturn(Optional.empty());
        when(repository.findTopByEmailIgnoreCaseAndConsumedFalseOrderByCreatedAtDesc(anyString()))
                .thenReturn(Optional.empty());
        when(repository.countByEmailIgnoreCaseAndCreatedAtAfter(anyString(), any(Instant.class))).thenReturn(0L);
        when(repository.save(any(EmailVerification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.requestCode(" Student@Student.MUST.edu.mo ");

        ArgumentCaptor<EmailVerification> saved = ArgumentCaptor.forClass(EmailVerification.class);
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(repository, org.mockito.Mockito.atLeastOnce()).save(saved.capture());
        verify(sender).send(eq("student@student.must.edu.mo"), code.capture(), eq(10L));
        assertThat(code.getValue()).matches("^[0-9]{6}$");
        assertThat(saved.getValue().getCodeHash()).isNotEqualTo(code.getValue());
        assertThat(encoder.matches(code.getValue(), saved.getValue().getCodeHash())).isTrue();
        assertThat(saved.getValue().isConsumed()).isFalse();
    }

    @Test
    @DisplayName("A second code cannot be sent during the cooldown")
    void cooldownBlocksResend() {
        EmailVerification latest = verification("123456", Instant.now(), Instant.now().plusSeconds(600), 0);
        when(repository.findTopByEmailIgnoreCaseOrderByCreatedAtDesc("student@student.must.edu.mo"))
                .thenReturn(Optional.of(latest));

        assertThatThrownBy(() -> service.requestCode("student@student.must.edu.mo"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
        verify(sender, never()).send(anyString(), anyString(), org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    @DisplayName("The daily request limit is enforced")
    void dailyLimitBlocksRequests() {
        EmailVerification latest = verification("123456",
                Instant.now().minusSeconds(120), Instant.now().plusSeconds(480), 0);
        when(repository.findTopByEmailIgnoreCaseOrderByCreatedAtDesc("student@student.must.edu.mo"))
                .thenReturn(Optional.of(latest));
        when(repository.countByEmailIgnoreCaseAndCreatedAtAfter(anyString(), any(Instant.class)))
                .thenReturn(5L);

        assertThatThrownBy(() -> service.requestCode("student@student.must.edu.mo"))
                .isInstanceOfSatisfying(BizException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
        verify(sender, never()).send(anyString(), anyString(), org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    @DisplayName("The correct code is accepted once and consumed")
    void correctCodeIsConsumed() {
        EmailVerification latest = verification("123456",
                Instant.now(), Instant.now().plusSeconds(600), 0);
        when(repository.findTopByEmailIgnoreCaseAndConsumedFalseOrderByCreatedAtDesc(
                "student@student.must.edu.mo")).thenReturn(Optional.of(latest));

        service.verifyAndConsume("student@student.must.edu.mo", "123456");

        assertThat(latest.isConsumed()).isTrue();
        verify(repository).save(latest);
    }

    @Test
    @DisplayName("An expired code is rejected")
    void expiredCodeIsRejected() {
        EmailVerification latest = verification("123456",
                Instant.now().minusSeconds(700), Instant.now().minusSeconds(100), 0);
        when(repository.findTopByEmailIgnoreCaseAndConsumedFalseOrderByCreatedAtDesc(anyString()))
                .thenReturn(Optional.of(latest));

        assertThatThrownBy(() -> service.verifyAndConsume("student@student.must.edu.mo", "123456"))
                .isInstanceOf(BizException.class);
        assertThat(latest.isConsumed()).isFalse();
    }

    @Test
    @DisplayName("A wrong code increments attempts and is never accepted")
    void wrongCodeIncrementsAttempts() {
        EmailVerification latest = verification("123456",
                Instant.now(), Instant.now().plusSeconds(600), 0);
        when(repository.findTopByEmailIgnoreCaseAndConsumedFalseOrderByCreatedAtDesc(anyString()))
                .thenReturn(Optional.of(latest));

        assertThatThrownBy(() -> service.verifyAndConsume("student@student.must.edu.mo", "654321"))
                .isInstanceOf(BizException.class);
        assertThat(latest.getAttempts()).isEqualTo(1);
        assertThat(latest.isConsumed()).isFalse();
        verify(repository).save(latest);
    }

    @Test
    @DisplayName("A code cannot be guessed after five failures")
    void attemptLimitIsEnforced() {
        EmailVerification latest = verification("123456",
                Instant.now(), Instant.now().plusSeconds(600), 5);
        when(repository.findTopByEmailIgnoreCaseAndConsumedFalseOrderByCreatedAtDesc(anyString()))
                .thenReturn(Optional.of(latest));

        assertThatThrownBy(() -> service.verifyAndConsume("student@student.must.edu.mo", "123456"))
                .isInstanceOf(BizException.class);
        assertThat(latest.isConsumed()).isFalse();
    }

    private EmailVerification verification(String code, Instant created, Instant expires, int attempts) {
        EmailVerification verification = new EmailVerification();
        verification.setEmail("student@student.must.edu.mo");
        verification.setCodeHash(encoder.encode(code));
        verification.setCreatedAt(created);
        verification.setExpiresAt(expires);
        verification.setAttempts(attempts);
        verification.setConsumed(false);
        return verification;
    }
}
