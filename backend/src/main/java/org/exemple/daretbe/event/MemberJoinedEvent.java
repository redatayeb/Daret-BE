package org.exemple.daretbe.event;

public record MemberJoinedEvent(
        Long groupId,
        String groupName,
        Long organizerUserId,
        Long joinedUserId,
        String joinedUserName) {}
