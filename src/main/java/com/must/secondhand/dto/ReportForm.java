package com.must.secondhand.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A user flags a listing for moderation. */
public record ReportForm(
        @NotBlank(message = "Please describe the problem")
        @Size(max = 300, message = "Reason must be at most 300 characters")
        String reason
) {
}
