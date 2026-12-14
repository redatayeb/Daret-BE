package org.exemple.daretbe.service;

import java.util.List;
import org.exemple.daretbe.dto.group.GroupResponse;
import org.exemple.daretbe.dto.membership.InviteCodeResponse;
import org.exemple.daretbe.dto.membership.MemberResponse;
import org.exemple.daretbe.dto.membership.MyGroupResponse;

public interface MembershipService {

    GroupResponse joinGroup(String inviteCode, Long userId);

    List<MemberResponse> listMembers(Long groupId, Long requesterId);

    void leaveGroup(Long groupId, Long userId);

    void removeMember(Long groupId, Long targetUserId, Long requesterId);

    InviteCodeResponse regenerateInviteCode(Long groupId, Long requesterId);

    List<MyGroupResponse> listMyGroups(Long userId);
}
