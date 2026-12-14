package org.exemple.daretbe.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.exemple.daretbe.dto.contribution.ContributionResponse;
import org.exemple.daretbe.dto.contribution.DeclareContributionRequest;
import org.exemple.daretbe.dto.contribution.ProofMetadataDto;
import org.exemple.daretbe.dto.contribution.RejectContributionRequest;
import org.exemple.daretbe.entity.Contribution;
import org.exemple.daretbe.entity.ContributionHistory;
import org.exemple.daretbe.entity.ContributionProof;
import org.exemple.daretbe.entity.ContributionStatus;
import org.exemple.daretbe.entity.Membership;
import org.exemple.daretbe.entity.MembershipRole;
import org.exemple.daretbe.entity.Round;
import org.exemple.daretbe.entity.User;
import org.exemple.daretbe.event.ContributionConfirmedEvent;
import org.exemple.daretbe.event.ContributionDeclaredEvent;
import org.exemple.daretbe.event.ContributionRejectedEvent;
import org.exemple.daretbe.exception.BusinessRuleException;
import org.exemple.daretbe.exception.ResourceNotFoundException;
import org.exemple.daretbe.mapper.ContributionMapper;
import org.exemple.daretbe.repository.ContributionHistoryRepository;
import org.exemple.daretbe.repository.ContributionProofRepository;
import org.exemple.daretbe.repository.ContributionRepository;
import org.exemple.daretbe.repository.DaretGroupRepository;
import org.exemple.daretbe.repository.MembershipRepository;
import org.exemple.daretbe.repository.RoundRepository;
import org.exemple.daretbe.repository.UserRepository;
import org.exemple.daretbe.service.ContributionService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ContributionServiceImpl implements ContributionService {

    private final ContributionRepository contributionRepository;
    private final ContributionProofRepository contributionProofRepository;
    private final ContributionHistoryRepository contributionHistoryRepository;
    private final RoundRepository roundRepository;
    private final DaretGroupRepository daretGroupRepository;
    private final MembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final ContributionMapper contributionMapper;
    private final Clock clock;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public List<ContributionResponse> listRoundContributions(Long roundId, Long requesterId) {
        Round round = roundRepository
                .findById(roundId)
                .orElseThrow(() -> new ResourceNotFoundException("Round not found: " + roundId));

        Long groupId = round.getGroup().getId();
        if (!membershipRepository.existsByGroupIdAndUserId(groupId, requesterId)) {
            throw new AccessDeniedException("You must be a member of this group to view contributions");
        }

        LocalDate today = LocalDate.now(clock);
        List<Contribution> contributions =
                contributionRepository.findAllWithMemberByRoundIdOrderByMembershipPayoutOrderAsc(roundId);
        Map<Long, ProofMetadataDto> proofs = loadProofMap(contributions);
        return contributions.stream()
                .map(c -> contributionMapper.toResponse(c, isLate(c, today), proofs.get(c.getId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ContributionResponse> listMyContributions(Long groupId, Long requesterId) {
        if (!daretGroupRepository.existsById(groupId)) {
            throw new ResourceNotFoundException("Daret group not found: " + groupId);
        }
        if (!membershipRepository.existsByGroupIdAndUserId(groupId, requesterId)) {
            throw new AccessDeniedException("You must be a member of this group to view your contributions");
        }

        LocalDate today = LocalDate.now(clock);
        List<Contribution> contributions =
                contributionRepository.findAllByRoundGroupIdAndMembershipUserIdOrderByRoundRoundNumberAsc(
                        groupId, requesterId);
        Map<Long, ProofMetadataDto> proofs = loadProofMap(contributions);
        return contributions.stream()
                .map(c -> contributionMapper.toResponse(c, isLate(c, today), proofs.get(c.getId())))
                .toList();
    }

    @Override
    @Transactional
    public ContributionResponse declareContribution(
            Long contributionId, DeclareContributionRequest request, Long requesterId) {
        Contribution contribution = findContributionOrThrow(contributionId);
        Long ownerUserId = contribution.getMembership().getUser().getId();
        if (!ownerUserId.equals(requesterId)) {
            throw new AccessDeniedException("You can only declare your own contribution");
        }

        if (contribution.getStatus() != ContributionStatus.PENDING) {
            throw new BusinessRuleException("Only PENDING contributions can be declared");
        }

        ContributionStatus fromStatus = contribution.getStatus();
        Instant now = Instant.now(clock);
        LocalDate today = LocalDate.now(clock);

        contribution.setStatus(ContributionStatus.DECLARED);
        contribution.setPaidAt(now);
        contribution.setPaymentDate(
                request != null && request.paymentDate() != null ? request.paymentDate() : today);
        contribution.setNote(
                request != null && request.note() != null && !request.note().isBlank()
                        ? request.note().trim()
                        : null);

        Contribution saved = contributionRepository.save(contribution);
        recordHistory(saved, fromStatus, ContributionStatus.DECLARED, requesterId, null, now);
        eventPublisher.publishEvent(new ContributionDeclaredEvent(
                saved.getId(), saved.getRound().getGroup().getId(),
                saved.getRound().getGroup().getName(), saved.getRound().getGroup().getOwner().getId(),
                requesterId, saved.getMembership().getUser().getFullName(),
                saved.getRound().getRoundNumber(), saved.getAmount()));
        return contributionMapper.toResponse(saved, isLate(saved, today));
    }

    @Override
    @Transactional
    public ContributionResponse confirmContribution(Long contributionId, Long requesterId) {
        Contribution contribution = findContributionOrThrow(contributionId);
        Long groupId = contribution.getRound().getGroup().getId();
        requireOrganizer(groupId, requesterId, "Only the group organizer can confirm contributions");

        if (contribution.getStatus() == ContributionStatus.CONFIRMED) {
            throw new BusinessRuleException("Contribution is already confirmed");
        }

        ContributionStatus fromStatus = contribution.getStatus();
        Instant now = Instant.now(clock);
        LocalDate today = LocalDate.now(clock);
        User actor = userRepository
                .findById(requesterId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + requesterId));

        contribution.setStatus(ContributionStatus.CONFIRMED);
        contribution.setConfirmedAt(now);
        contribution.setRecordedBy(actor);
        if (contribution.getPaymentDate() == null) {
            contribution.setPaymentDate(today);
        }
        if (contribution.getPaidAt() == null) {
            contribution.setPaidAt(now);
        }

        Contribution saved = contributionRepository.save(contribution);
        recordHistory(saved, fromStatus, ContributionStatus.CONFIRMED, requesterId, null, now);
        eventPublisher.publishEvent(new ContributionConfirmedEvent(
                saved.getId(), saved.getRound().getGroup().getId(),
                saved.getRound().getGroup().getName(), saved.getMembership().getUser().getId(),
                saved.getRound().getRoundNumber(), saved.getAmount()));
        return contributionMapper.toResponse(saved, isLate(saved, today));
    }

    @Override
    @Transactional
    public ContributionResponse rejectContribution(
            Long contributionId, RejectContributionRequest request, Long requesterId) {
        Contribution contribution = findContributionOrThrow(contributionId);
        Long groupId = contribution.getRound().getGroup().getId();
        requireOrganizer(groupId, requesterId, "Only the group organizer can reject contributions");

        if (contribution.getStatus() != ContributionStatus.DECLARED) {
            throw new BusinessRuleException("Only DECLARED contributions can be rejected");
        }

        Instant now = Instant.now(clock);
        LocalDate today = LocalDate.now(clock);

        contribution.setStatus(ContributionStatus.PENDING);
        contribution.setPaidAt(null);
        contribution.setPaymentDate(null);

        Contribution saved = contributionRepository.save(contribution);
        recordHistory(
                saved,
                ContributionStatus.DECLARED,
                ContributionStatus.PENDING,
                requesterId,
                request.reason().trim(),
                now);
        eventPublisher.publishEvent(new ContributionRejectedEvent(
                saved.getId(), saved.getRound().getGroup().getId(),
                saved.getRound().getGroup().getName(), saved.getMembership().getUser().getId(),
                saved.getRound().getRoundNumber(), request.reason().trim()));
        return contributionMapper.toResponse(saved, isLate(saved, today));
    }

    private Contribution findContributionOrThrow(Long contributionId) {
        return contributionRepository
                .findWithDetailsById(contributionId)
                .orElseThrow(() -> new ResourceNotFoundException("Contribution not found: " + contributionId));
    }

    private void requireOrganizer(Long groupId, Long userId, String message) {
        Membership membership = membershipRepository
                .findByGroupIdAndUserId(groupId, userId)
                .orElseThrow(() -> new AccessDeniedException(message));
        if (membership.getRole() != MembershipRole.ORGANIZER) {
            throw new AccessDeniedException(message);
        }
    }

    private void recordHistory(
            Contribution contribution,
            ContributionStatus fromStatus,
            ContributionStatus toStatus,
            Long actorUserId,
            String reason,
            Instant now) {
        User actor = userRepository.getReferenceById(actorUserId);
        ContributionHistory history = ContributionHistory.builder()
                .contribution(contribution)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .actorUser(actor)
                .reason(reason)
                .createdAt(now)
                .build();
        contributionHistoryRepository.save(history);
    }

    private Map<Long, ProofMetadataDto> loadProofMap(List<Contribution> contributions) {
        if (contributions.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = contributions.stream().map(Contribution::getId).toList();
        return contributionProofRepository.findAllByContributionIdIn(ids).stream()
                .collect(Collectors.toMap(
                        p -> p.getContribution().getId(),
                        p -> new ProofMetadataDto(
                                p.getOriginalFilename(),
                                p.getContentType(),
                                p.getSizeBytes(),
                                p.getUploadedAt())));
    }

    private boolean isLate(Contribution contribution, LocalDate today) {
        return contribution.getStatus() != ContributionStatus.CONFIRMED
                && today.isAfter(contribution.getRound().getDueDate());
    }
}
