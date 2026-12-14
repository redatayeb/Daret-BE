package org.exemple.daretbe.event;

import java.util.List;

public record GroupStartedEvent(
        Long groupId,
        String groupName,
        List<Long> memberUserIds) {}
