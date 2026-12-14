package org.exemple.daretbe.dto.round;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.exemple.daretbe.dto.membership.MemberResponse;
import org.exemple.daretbe.entity.RoundStatus;

public record RoundResponse(
        Long id,
        Integer roundNumber,
        LocalDate dueDate,
        RoundStatus status,
        BigDecimal expectedAmount,
        MemberResponse recipient,
        Instant paidOutAt) {}
