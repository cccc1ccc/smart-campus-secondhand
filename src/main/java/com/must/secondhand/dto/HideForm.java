package com.must.secondhand.dto;

import jakarta.validation.constraints.Size;

/** Optional reason attached to a moderation action. */
public record HideForm(
        @Size(max = 200, message = "Reason must be at most 200 characters")
        String reason
) {
    public String reasonOrNull() {
        return reason == null || reason.isBlank() ? null : reason.trim();
    }
}
