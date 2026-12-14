package org.exemple.daretbe.service.impl;

import lombok.RequiredArgsConstructor;
import org.exemple.daretbe.dto.group.CreateGroupRequest;
import org.exemple.daretbe.dto.group.GroupResponse;
import org.exemple.daretbe.entity.DaretGroup;
import org.exemple.daretbe.entity.GroupStatus;
import org.exemple.daretbe.entity.Membership;
import org.exemple.daretbe.entity.MembershipRole;
import org.exemple.daretbe.entity.User;
import org.exemple.daretbe.exception.BusinessRuleException;
import org.exemple.daretbe.exception.ResourceNotFoundException;
import org.exemple.daretbe.mapper.DaretGroupMapper;
import org.exemple.daretbe.repository.DaretGroupRepository;
import org.exemple.daretbe.repository.MembershipRepository;
import org.exemple.daretbe.repository.UserRepository;
import org.exemple.daretbe.service.DaretGroupService;
import org.exemple.daretbe.service.InviteCodeGenerator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DaretGroupServiceImpl implements DaretGroupService {

    private final DaretGroupRepository daretGroupRepository;
    private final MembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final DaretGroupMapper daretGroupMapper;
    private final InviteCodeGenerator inviteCodeGenerator;

    @Override
    @Transactional
    public GroupResponse createGroup(CreateGroupRequest request, Long ownerId) {
        User owner = userRepository
                .findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + ownerId));

        DaretGroup group = DaretGroup.builder()
                .name(request.name().trim())
                .description(request.description() != null ? request.description().trim() : null)
                .monthlyAmount(request.monthlyAmount())
                .maxMembers(request.maxMembers())
                .status(GroupStatus.DRAFT)
                .startDate(request.startDate())
                .inviteCode(inviteCodeGenerator.generateUniqueCode())
                .owner(owner)
                .build();

        DaretGroup savedGroup = daretGroupRepository.save(group);

        // Enroll the creator as the initial group organizer in payout position 1.
        Membership ownerMembership = Membership.builder()
                .group(savedGroup)
                .user(owner)
                .payoutOrder(1)
                .role(MembershipRole.ORGANIZER)
                .build();
        membershipRepository.save(ownerMembership);

        return daretGroupMapper.toResponse(savedGroup);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<GroupResponse> listGroups(Long userId, Pageable pageable) {
        return daretGroupRepository
                .findAllAccessibleByUser(userId, pageable)
                .map(daretGroupMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public GroupResponse getGroup(Long groupId, Long userId) {
        DaretGroup group = daretGroupRepository
                .findWithOwnerById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Daret group not found: " + groupId));

        boolean isOwner = group.getOwner().getId().equals(userId);
        if (!isOwner && !membershipRepository.existsByGroupIdAndUserId(groupId, userId)) {
            throw new AccessDeniedException("You do not have access to this Daret group");
        }

        return daretGroupMapper.toResponse(group);
    }

    @Override
    @Transactional
    public void deleteGroup(Long groupId, Long userId) {
        DaretGroup group = daretGroupRepository
                .findWithOwnerById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Daret group not found: " + groupId));

        if (!group.getOwner().getId().equals(userId)) {
            throw new AccessDeniedException("Only the organizer can delete this group");
        }

        if (group.getStatus() != GroupStatus.DRAFT) {
            throw new BusinessRuleException("Only groups in DRAFT status can be deleted");
        }

        daretGroupRepository.delete(group);
    }
}
