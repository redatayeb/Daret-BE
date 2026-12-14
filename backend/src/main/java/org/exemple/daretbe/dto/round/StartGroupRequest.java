package org.exemple.daretbe.dto.round;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record StartGroupRequest(
        @NotNull(message = "Payout order mode is required")
        PayoutOrderMode payoutOrder,
        List<Long> memberIds) {}
