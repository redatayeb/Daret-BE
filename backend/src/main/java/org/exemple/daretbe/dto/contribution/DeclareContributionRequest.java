package org.exemple.daretbe.dto.contribution;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record DeclareContributionRequest(
        @Size(max = 300, message = "Note must not exceed 300 characters")
        String note,
        LocalDate paymentDate) {}
