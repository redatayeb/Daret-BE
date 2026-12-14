package org.exemple.daretbe.service.impl;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.exemple.daretbe.dto.contribution.ProofMetadataDto;
import org.exemple.daretbe.entity.Contribution;
import org.exemple.daretbe.entity.ContributionHistory;
import org.exemple.daretbe.entity.ContributionProof;
import org.exemple.daretbe.entity.ContributionStatus;
import org.exemple.daretbe.entity.Membership;
import org.exemple.daretbe.entity.MembershipRole;
import org.exemple.daretbe.entity.User;
import org.exemple.daretbe.exception.BusinessRuleException;
import org.exemple.daretbe.exception.InvalidRequestException;
import org.exemple.daretbe.exception.ResourceNotFoundException;
import org.exemple.daretbe.repository.ContributionHistoryRepository;
import org.exemple.daretbe.repository.ContributionProofRepository;
import org.exemple.daretbe.repository.ContributionRepository;
import org.exemple.daretbe.repository.MembershipRepository;
import org.exemple.daretbe.repository.UserRepository;
import org.exemple.daretbe.service.ContributionProofService;
import org.exemple.daretbe.storage.FileStorage;
import org.exemple.daretbe.storage.ProofContentTypeDetector;
import org.springframework.core.io.Resource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class ContributionProofServiceImpl implements ContributionProofService {

    static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024;

    private final ContributionRepository contributionRepository;
    private final ContributionProofRepository proofRepository;
    private final ContributionHistoryRepository historyRepository;
    private final MembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final FileStorage fileStorage;
    private final ProofContentTypeDetector contentTypeDetector;
    private final Clock clock;

    /**
     * Consistency order:
     * 1. Write new file to storage and register rollback cleanup.
     * 2. Upsert contribution_proof row and write contribution_history.
     * 3. On commit, delete the replaced old file (if any).
     */
    @Override
    @Transactional
    public ProofMetadataDto uploadProof(Long contributionId, MultipartFile file, Long requesterId) {
        if (file == null || file.isEmpty()) {
            throw new InvalidRequestException("Proof file is required");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new InvalidRequestException("Proof file exceeds maximum allowed size of 5 MB");
        }

        Contribution contribution = findContributionOrThrow(contributionId);
        requireOwner(contribution, requesterId);
        requireModifiableStatus(contribution);

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to read uploaded file", ex);
        }

        var detected = contentTypeDetector.detect(bytes);
        String sanitizedOriginal =
                contentTypeDetector.sanitizeFilename(file.getOriginalFilename(), detected.extension());

        String newStoredFilename = fileStorage.save(bytes, detected.extension());
        deleteOnRollback(newStoredFilename);

        Instant now = Instant.now(clock);
        ContributionProof existing = proofRepository.findByContributionId(contributionId).orElse(null);
        boolean isReplace = existing != null;

        if (isReplace) {
            String oldStoredFilename = existing.getStoredFilename();
            existing.setOriginalFilename(sanitizedOriginal);
            existing.setStoredFilename(newStoredFilename);
            existing.setContentType(detected.contentType());
            existing.setSizeBytes(bytes.length);
            existing.setUploadedAt(now);
            proofRepository.save(existing);
            deleteAfterCommit(oldStoredFilename);
        } else {
            proofRepository.save(ContributionProof.builder()
                    .contribution(contribution)
                    .originalFilename(sanitizedOriginal)
                    .storedFilename(newStoredFilename)
                    .contentType(detected.contentType())
                    .sizeBytes(bytes.length)
                    .uploadedAt(now)
                    .build());
        }

        recordHistory(
                contribution,
                requesterId,
                isReplace ? "Preuve remplacée" : "Preuve ajoutée",
                now);

        return new ProofMetadataDto(sanitizedOriginal, detected.contentType(), bytes.length, now);
    }

    @Override
    @Transactional(readOnly = true)
    public ProofDownload downloadProof(Long contributionId, Long requesterId) {
        Contribution contribution = findContributionOrThrow(contributionId);
        requireOwnerOrOrganizer(contribution, requesterId);

        ContributionProof proof = proofRepository
                .findByContributionId(contributionId)
                .orElseThrow(() -> new ResourceNotFoundException("Proof not found for contribution: " + contributionId));

        Resource resource = fileStorage.load(proof.getStoredFilename());
        return new ProofDownload(
                resource, proof.getContentType(), proof.getOriginalFilename(), proof.getSizeBytes());
    }

    @Override
    @Transactional(readOnly = true)
    public ProofMetadataDto getMetadata(Long contributionId, Long requesterId) {
        Contribution contribution = findContributionOrThrow(contributionId);
        requireOwnerOrOrganizer(contribution, requesterId);

        ContributionProof proof = proofRepository
                .findByContributionId(contributionId)
                .orElseThrow(() -> new ResourceNotFoundException("Proof not found for contribution: " + contributionId));

        return new ProofMetadataDto(
                proof.getOriginalFilename(),
                proof.getContentType(),
                proof.getSizeBytes(),
                proof.getUploadedAt());
    }

    @Override
    @Transactional
    public void deleteProof(Long contributionId, Long requesterId) {
        Contribution contribution = findContributionOrThrow(contributionId);
        requireOwner(contribution, requesterId);
        requireModifiableStatus(contribution);

        ContributionProof proof = proofRepository
                .findByContributionId(contributionId)
                .orElseThrow(() -> new ResourceNotFoundException("Proof not found for contribution: " + contributionId));

        String storedFilename = proof.getStoredFilename();
        proofRepository.delete(proof);
        deleteAfterCommit(storedFilename);

        recordHistory(contribution, requesterId, "Preuve supprimée", Instant.now(clock));
    }

    private Contribution findContributionOrThrow(Long contributionId) {
        return contributionRepository
                .findWithDetailsById(contributionId)
                .orElseThrow(() -> new ResourceNotFoundException("Contribution not found: " + contributionId));
    }

    private void requireOwner(Contribution contribution, Long requesterId) {
        if (!contribution.getMembership().getUser().getId().equals(requesterId)) {
            throw new AccessDeniedException("Only the contribution owner can modify its proof");
        }
    }

    private void requireOwnerOrOrganizer(Contribution contribution, Long requesterId) {
        if (contribution.getMembership().getUser().getId().equals(requesterId)) {
            return;
        }
        Long groupId = contribution.getRound().getGroup().getId();
        Membership membership = membershipRepository
                .findByGroupIdAndUserId(groupId, requesterId)
                .orElseThrow(() -> new AccessDeniedException("You do not have access to this proof"));
        if (membership.getRole() != MembershipRole.ORGANIZER) {
            throw new AccessDeniedException("Only the owner or group organizer can access this proof");
        }
    }

    private void requireModifiableStatus(Contribution contribution) {
        if (contribution.getStatus() == ContributionStatus.CONFIRMED) {
            throw new BusinessRuleException("Cannot modify proof of a confirmed contribution");
        }
    }

    private void recordHistory(Contribution contribution, Long actorUserId, String reason, Instant now) {
        User actor = userRepository.getReferenceById(actorUserId);
        historyRepository.save(ContributionHistory.builder()
                .contribution(contribution)
                .fromStatus(contribution.getStatus())
                .toStatus(contribution.getStatus())
                .actorUser(actor)
                .reason(reason)
                .createdAt(now)
                .build());
    }

    private void deleteOnRollback(String storedFilename) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    fileStorage.delete(storedFilename);
                }
            }
        });
    }

    private void deleteAfterCommit(String storedFilename) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            fileStorage.delete(storedFilename);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                fileStorage.delete(storedFilename);
            }
        });
    }
}
