package org.exemple.daretbe.dto.contribution;

import java.time.Instant;

public record ProofMetadataDto(
        String filename,
        String contentType,
        long sizeBytes,
        Instant uploadedAt) {}
