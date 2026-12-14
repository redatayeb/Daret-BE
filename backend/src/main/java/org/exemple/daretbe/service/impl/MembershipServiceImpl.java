package org.exemple.daretbe.service.impl;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.exemple.daretbe.dto.group.GroupResponse;
import org.exemple.daretbe.dto.membership.InviteCodeResponse;
import org.exemple.daretbe.dto.membership.MemberResponse;
import org.exemple.daretbe.dto.membership.MyGroupResponse;
import org.exemple.daretbe.entity.DaretGroup;
import org.exemple.daretbe.entity.GroupStatus;
import org.exemple.daretbe.entity.Membership;
import org.exemple.daretbe.entity.MembershipRole;
import org.exemple.daretbe.entity.User;
import org.exemple.daretbe.event.MemberJoinedEvent;
import org.exemple.daretbe.exception.BusinessRuleException;
import org.exemple.daretbe.exception.DuplicateResourceException;
import org.exemple.daretbe.exception.ResourceNotFoundException;
import org.exemple.daretbe.mapper.DaretGroupMapper;
import org.exemple.daretbe.mapper.MembershipMapper;
import org.exemple.daretbe.repository.DaretGroupRepository;
import org.exemple.daretbe.repository.MembershipRepository;
import org.exemple.daretbe.repository.UserRepository;
import org.exemple.daretbe.service.InviteCodeGenerator;
import org.exemple.daretbe.service.MembershipService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MembershipServiceImpl implements MembershipService {

    private final DaretGroupRepository daretGroupRepository;
    private final MembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final DaretGroupMapper daretGroupMapper;
    private final MembershipMapper membershipMapper;
    private final InviteCodeGenerator inviteCodeGenerator;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public GroupResponse joinGroup(String inviteCode, Long userId) {
        DaretGroup group = daretGroupRepository
                .findWithOwnerByInviteCode(inviteCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Invalid invite code"));

        if (group.getStatus() != GroupStatus.DRAFT) {
            throw new BusinessRuleException("Members can only join a group while it is in DRAFT status");
        }

        if (membershipRepository.existsByGroupIdAndUserId(group.getId(), userId)) {
            throw new DuplicateResourceException("You are already a member of this group");
        }

        long currentMemberCount = membershipRepository.countByGroupId(group.getId());
        if (currentMemberCount >= group.getMaxMembers()) {
            throw new BusinessRuleException("This Daret group is already full");
        }

        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        int nextPayoutOrder = membershipRepository.findMaxPayoutOrderByGroupId(group.getId()) + 1;

        Membership membership = Membership.builder()
                .group(group)
                .user(user)
                .payoutOrder(nextPayoutOrder)
                .role(MembershipRole.MEMBER)
                .build();
        membershipRepository.save(membership);
        eventPublisher.publishEvent(new MemberJoinedEvent(
                group.getId(), group.getName(), group.getOwner().getId(),
                userId, user.getFullName()));

        return daretGroupMapper.toResponse(group);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MemberResponse> listMembers(Long groupId, Long requesterId) {
        if (!daretGroupRepository.existsById(groupId)) {
            throw new ResourceNotFoundException("Daret group not found: " + groupId);
        }

        if (!membershipRepository.existsByGroupIdAndUserId(groupId, requesterId)) {
            throw new AccessDeniedException("You must be a member of this group to view its members");
        }

        return membershipRepository.findAllWithUserByGroupIdOrderByPayoutOrderAsc(groupId).stream()
                .map(membershipMapper::toMemberResponse)
                .toList();
    }

    @Override
    @Transactional
    public void leaveGroup(Long groupId, Long userId) {
        DaretGroup group = findGroupOrThrow(groupId);

        Membership membership = membershipRepository
                .findByGroupIdAndUserId(groupId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("You are not a member of this group"));

        if (membership.getRole() == MembershipRole.ORGANIZER) {
            throw new BusinessRuleException(
                    "The organizer cannot leave the group; delete the group while it is in DRAFT status instead");
        }

        if (group.getStatus() != GroupStatus.DRAFT) {
            throw new BusinessRuleException("Members can only leave a group while it is in DRAFT status");
        }

        membershipRepository.delete(membership);
    }

    @Override
    @Transactional
    public void removeMember(Long groupId, Long targetUserId, Long requesterId) {
        DaretGroup group = findGroupOrThrow(groupId);
        requireOrganizer(groupId, requesterId, "Only the group organizer can remove members");

        if (group.getStatus() != GroupStatus.DRAFT) {
            throw new BusinessRuleException("Members can only be removed while the group is in DRAFT status");
        }

        if (targetUserId.equals(requesterId)) {
            throw new BusinessRuleException("The organizer cannot remove themselves from the group");
        }

        Membership targetMembership = membershipRepository
                .findByGroupIdAndUserId(groupId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found in this group"));

        membershipRepository.delete(targetMembership);
    }

    @Override
    @Transactional
    public InviteCodeResponse regenerateInviteCode(Long groupId, Long requesterId) {
        DaretGroup group = findGroupOrThrow(groupId);
        requireOrganizer(groupId, requesterId, "Only the group organizer can regenerate the invite code");

        group.setInviteCode(inviteCodeGenerator.generateUniqueCode());
        DaretGroup saved = daretGroupRepository.save(group);
        return new InviteCodeResponse(saved.getInviteCode());
    }

    @Override
    @Transactional(readOnly = true)
    public List<MyGroupResponse> listMyGroups(Long userId) {
        return membershipRepository.findAllWithGroupByUserIdOrderByJoinedAtDesc(userId).stream()
                .map(membershipMapper::toMyGroupResponse)
                .toList();
    }

    private DaretGroup findGroupOrThrow(Long groupId) {
        return daretGroupRepository
                .findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Daret group not found: " + groupId));
    }

    private void requireOrganizer(Long groupId, Long userId, String message) {
        Membership requesterMembership = membershipRepository
                .findByGroupIdAndUserId(groupId, userId)
                .orElseThrow(() -> new AccessDeniedException(message));

        if (requesterMembership.getRole() != MembershipRole.ORGANIZER) {
            throw new AccessDeniedException(message);
        }
    }
}
