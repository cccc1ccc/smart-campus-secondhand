package com.must.secondhand.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Ban or unban a user; the reason is shown to the banned account on its next login. */
public record BanForm(
        @NotNull(message = "banned is required")
        Boolean banned,

        @Size(max = 200, message = "Reason must be at most 200 characters")
        String reason
) {
    public boolean bannedValue() {
        return Boolean.TRUE.equals(banned);
    }
}
