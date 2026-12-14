package org.exemple.daretbe.dto.contribution;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.exemple.daretbe.dto.membership.MemberResponse;
import org.exemple.daretbe.entity.ContributionStatus;

public record ContributionResponse(
        Long id,
        Long roundId,
        Integer roundNumber,
        LocalDate dueDate,
        MemberResponse member,
        BigDecimal amount,
        ContributionStatus status,
        boolean late,
        String note,
        LocalDate paymentDate,
        Instant confirmedAt,
        ProofMetadataDto proof) {}
