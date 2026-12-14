package org.exemple.daretbe.service.impl;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.exemple.daretbe.dto.round.PayoutOrderMode;
import org.exemple.daretbe.dto.round.RoundResponse;
import org.exemple.daretbe.dto.round.StartGroupRequest;
import org.exemple.daretbe.entity.Contribution;
import org.exemple.daretbe.entity.ContributionStatus;
import org.exemple.daretbe.entity.DaretGroup;
import org.exemple.daretbe.entity.GroupStatus;
import org.exemple.daretbe.entity.Membership;
import org.exemple.daretbe.entity.MembershipRole;
import org.exemple.daretbe.entity.Round;
import org.exemple.daretbe.entity.RoundStatus;
import org.exemple.daretbe.event.GroupStartedEvent;
import org.exemple.daretbe.event.RoundClosedEvent;
import org.exemple.daretbe.exception.BusinessRuleException;
import org.exemple.daretbe.exception.InvalidRequestException;
import org.exemple.daretbe.exception.ResourceNotFoundException;
import org.exemple.daretbe.mapper.RoundMapper;
import org.exemple.daretbe.repository.ContributionRepository;
import org.exemple.daretbe.repository.DaretGroupRepository;
import org.exemple.daretbe.repository.MembershipRepository;
import org.exemple.daretbe.repository.RoundRepository;
import org.exemple.daretbe.service.RoundService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RoundServiceImpl implements RoundService {

    private final DaretGroupRepository daretGroupRepository;
    private final MembershipRepository membershipRepository;
    private final RoundRepository roundRepository;
    private final ContributionRepository contributionRepository;
    private final RoundMapper roundMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final SecureRandom secureRandom = new SecureRandom();

    @Override
    @Transactional
    public List<RoundResponse> startGroup(Long groupId, StartGroupRequest request, Long requesterId) {
        DaretGroup group = daretGroupRepository
                .findByIdForUpdate(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Daret group not found: " + groupId));

        Membership requester = membershipRepository
                .findByGroupIdAndUserId(groupId, requesterId)
                .orElseThrow(() -> new AccessDeniedException("Only the group organizer can start the group"));
        if (requester.getRole() != MembershipRole.ORGANIZER) {
            throw new AccessDeniedException("Only the group organizer can start the group");
        }

        if (group.getStatus() != GroupStatus.DRAFT) {
            throw new BusinessRuleException("Group can only be started while in DRAFT status");
        }

        List<Membership> members = membershipRepository.findAllWithUserByGroupIdOrderByPayoutOrderAsc(groupId);
        if (members.size() < 2) {
            throw new BusinessRuleException("At least 2 members are required to start a Daret group");
        }

        LocalDate today = LocalDate.now();
        LocalDate startDate = group.getStartDate() != null ? group.getStartDate() : today;
        if (startDate.isBefore(today)) {
            throw new InvalidRequestException("Group start date must be today or in the future");
        }

        List<Membership> orderedMembers = resolvePayoutOrder(request, members);
        for (int i = 0; i < orderedMembers.size(); i++) {
            orderedMembers.get(i).setPayoutOrder(i + 1);
        }
        membershipRepository.saveAll(orderedMembers);

        group.setStatus(GroupStatus.ACTIVE);
        group.setStartDate(startDate);
        daretGroupRepository.save(group);

        BigDecimal expectedAmount =
                group.getMonthlyAmount().multiply(BigDecimal.valueOf(orderedMembers.size()));

        List<Round> rounds = new ArrayList<>(orderedMembers.size());
        for (int i = 0; i < orderedMembers.size(); i++) {
            int roundNumber = i + 1;
            Round round = Round.builder()
                    .group(group)
                    .roundNumber(roundNumber)
                    .beneficiaryMembership(orderedMembers.get(i))
                    .dueDate(startDate.plusMonths(i))
                    .payoutAmount(expectedAmount)
                    .status(roundNumber == 1 ? RoundStatus.CURRENT : RoundStatus.UPCOMING)
                    .build();
            rounds.add(round);
        }

        List<Round> savedRounds = roundRepository.saveAll(rounds);

        List<Contribution> contributions = new ArrayList<>(savedRounds.size() * orderedMembers.size());
        for (Round round : savedRounds) {
            for (Membership member : orderedMembers) {
                contributions.add(Contribution.builder()
                        .round(round)
                        .membership(member)
                        .amount(group.getMonthlyAmount())
                        .status(ContributionStatus.PENDING)
                        .build());
            }
        }
        contributionRepository.saveAll(contributions);

        List<Long> memberUserIds = orderedMembers.stream().map(m -> m.getUser().getId()).toList();
        eventPublisher.publishEvent(new GroupStartedEvent(group.getId(), group.getName(), memberUserIds));

        return savedRounds.stream().map(roundMapper::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoundResponse> listRounds(Long groupId, Long requesterId) {
        ensureGroupMember(groupId, requesterId);
        return roundRepository.findAllByGroupIdOrderByRoundNumberAsc(groupId).stream()
                .map(roundMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RoundResponse getCurrentRound(Long groupId, Long requesterId) {
        ensureGroupMember(groupId, requesterId);
        return roundRepository
                .findFirstByGroupIdAndStatusOrderByRoundNumberAsc(groupId, RoundStatus.CURRENT)
                .map(roundMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("No current round found for group: " + groupId));
    }

    @Override
    @Transactional
    public RoundResponse closeRound(Long roundId, Long requesterId) {
        Round round = roundRepository
                .findByIdForUpdate(roundId)
                .orElseThrow(() -> new ResourceNotFoundException("Round not found: " + roundId));

        DaretGroup group = round.getGroup();
        Membership requester = membershipRepository
                .findByGroupIdAndUserId(group.getId(), requesterId)
                .orElseThrow(() -> new AccessDeniedException("Only the group organizer can close a round"));
        if (requester.getRole() != MembershipRole.ORGANIZER) {
            throw new AccessDeniedException("Only the group organizer can close a round");
        }

        if (round.getStatus() == RoundStatus.CLOSED) {
            throw new BusinessRuleException("Round is already closed");
        }
        if (round.getStatus() != RoundStatus.CURRENT) {
            throw new BusinessRuleException("Only the current round can be closed");
        }

        if (contributionRepository.existsByRoundIdAndStatusNot(roundId, ContributionStatus.CONFIRMED)) {
            throw new BusinessRuleException(
                    "All contributions must be confirmed before closing the round");
        }

        round.setStatus(RoundStatus.CLOSED);
        round.setPayoutDate(LocalDate.now());
        round.setPaidOutAt(Instant.now());
        Round savedRound = roundRepository.save(round);

        roundRepository
                .findByGroupIdAndRoundNumber(group.getId(), round.getRoundNumber() + 1)
                .ifPresentOrElse(
                        nextRound -> {
                            nextRound.setStatus(RoundStatus.CURRENT);
                            roundRepository.save(nextRound);
                        },
                        () -> {
                            group.setStatus(GroupStatus.COMPLETED);
                            daretGroupRepository.save(group);
                        });

        List<Long> memberUserIds = membershipRepository
                .findAllWithUserByGroupIdOrderByPayoutOrderAsc(group.getId())
                .stream()
                .map(m -> m.getUser().getId())
                .toList();
        eventPublisher.publishEvent(new RoundClosedEvent(
                savedRound.getId(), group.getId(), group.getName(), savedRound.getRoundNumber(),
                savedRound.getBeneficiaryMembership().getUser().getId(),
                savedRound.getPayoutAmount(), memberUserIds));

        return roundMapper.toResponse(savedRound);
    }

    private void ensureGroupMember(Long groupId, Long requesterId) {
        if (!daretGroupRepository.existsById(groupId)) {
            throw new ResourceNotFoundException("Daret group not found: " + groupId);
        }
        if (!membershipRepository.existsByGroupIdAndUserId(groupId, requesterId)) {
            throw new AccessDeniedException("You must be a member of this group to view its rounds");
        }
    }

    private List<Membership> resolvePayoutOrder(StartGroupRequest request, List<Membership> members) {
        if (request.payoutOrder() == PayoutOrderMode.RANDOM) {
            List<Membership> shuffled = new ArrayList<>(members);
            Collections.shuffle(shuffled, secureRandom);
            return shuffled;
        }

        List<Long> requestedIds = request.memberIds();
        if (requestedIds == null || requestedIds.size() != members.size()) {
            throw new InvalidRequestException(
                    "Manual payout order must contain every group member exactly once");
        }

        Set<Long> uniqueIds = new HashSet<>(requestedIds);
        if (uniqueIds.size() != members.size()) {
            throw new InvalidRequestException("Manual payout order contains duplicate member IDs");
        }

        Map<Long, Membership> byId =
                members.stream().collect(Collectors.toMap(Membership::getId, Function.identity()));

        List<Membership> ordered = new ArrayList<>(members.size());
        for (Long memberId : requestedIds) {
            Membership member = byId.get(memberId);
            if (member == null) {
                throw new InvalidRequestException("Invalid member ID in payout order: " + memberId);
            }
            ordered.add(member);
        }
        return ordered;
    }
}
