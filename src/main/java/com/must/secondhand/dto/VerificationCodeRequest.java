package com.must.secondhand.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request a one-time code for a MUST student e-mail address. */
public record VerificationCodeRequest(
        @NotBlank(message = "E-mail is required")
        @Email(message = "E-mail format is invalid")
        @Size(max = 120, message = "E-mail must be at most 120 characters")
        String email
) {
}
