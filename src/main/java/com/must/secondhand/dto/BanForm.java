package com.must.secondhand.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Ban or unban a user; the reason is shown to the banned account on its next login. */
public record BanForm(
        @NotNull(message = "banned is required")
        Boolean banned,

        @Size(max = 200, message = "Reason must be at most 200 characters")
        String reason,

        /** Ban length in hours; null or 0 means permanent. */
        @Min(value = 0, message = "Ban length cannot be negative")
        @Max(value = 8760, message = "Ban length must be at most one year")
        Integer untilHours
) {
    public boolean bannedValue() {
        return Boolean.TRUE.equals(banned);
    }
}
