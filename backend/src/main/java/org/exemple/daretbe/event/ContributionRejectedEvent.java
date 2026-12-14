package org.exemple.daretbe.event;

public record ContributionRejectedEvent(
        Long contributionId,
        Long groupId,
        String groupName,
        Long memberUserId,
        int roundNumber,
        String reason) {}
