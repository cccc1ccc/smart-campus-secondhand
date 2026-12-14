package com.must.secondhand.dto;

import com.must.secondhand.model.enums.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Registration form (REQ-1.1): five input fields plus the campus role. */
public record RegisterForm(
        @NotBlank(message = "Name is required")
        @Size(max = 60, message = "Name must be at most 60 characters")
        String name,

        @NotBlank(message = "Student number is required")
        @Pattern(regexp = "^[0-9]{6,20}$", message = "Student number must be 6-20 digits")
        String studentNo,

        @NotBlank(message = "E-mail is required")
        @Email(message = "E-mail format is invalid")
        @Size(max = 120, message = "E-mail must be at most 120 characters")
        String email,

        @NotBlank(message = "Verification code is required")
        @Pattern(regexp = "^[0-9]{6}$", message = "Verification code must be 6 digits")
        String verificationCode,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 64, message = "Password must be at least 8 characters")
        String password,

        @NotBlank(message = "Please repeat the password")
        String confirmPassword,

        /** Student by default so older clients keep working. */
        UserRole role,

        /** Explicit acceptance of the privacy notice, recorded with a timestamp server-side. */
        Boolean privacyAccepted
) {
    public UserRole roleOrDefault() {
        return role == null ? UserRole.STUDENT : role;
    }
}
