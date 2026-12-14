package org.exemple.daretbe.service;

import org.exemple.daretbe.dto.group.CreateGroupRequest;
import org.exemple.daretbe.dto.group.GroupResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface DaretGroupService {

    GroupResponse createGroup(CreateGroupRequest request, Long ownerId);

    Page<GroupResponse> listGroups(Long userId, Pageable pageable);

    GroupResponse getGroup(Long groupId, Long userId);

    void deleteGroup(Long groupId, Long userId);
}
