package org.exemple.daretbe.dto.contribution;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectContributionRequest(
        @NotBlank(message = "Rejection reason is required")
        @Size(max = 300, message = "Reason must not exceed 300 characters")
        String reason) {}
