package org.exemple.daretbe.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.exemple.daretbe.config.StorageProperties;
import org.exemple.daretbe.dto.contribution.ProofMetadataDto;
import org.exemple.daretbe.entity.Contribution;
import org.exemple.daretbe.entity.ContributionHistory;
import org.exemple.daretbe.entity.ContributionProof;
import org.exemple.daretbe.entity.ContributionStatus;
import org.exemple.daretbe.entity.DaretGroup;
import org.exemple.daretbe.entity.Membership;
import org.exemple.daretbe.entity.MembershipRole;
import org.exemple.daretbe.entity.Round;
import org.exemple.daretbe.entity.User;
import org.exemple.daretbe.exception.BusinessRuleException;
import org.exemple.daretbe.exception.InvalidRequestException;
import org.exemple.daretbe.repository.ContributionHistoryRepository;
import org.exemple.daretbe.repository.ContributionProofRepository;
import org.exemple.daretbe.repository.ContributionRepository;
import org.exemple.daretbe.repository.MembershipRepository;
import org.exemple.daretbe.repository.UserRepository;
import org.exemple.daretbe.storage.LocalFileStorage;
import org.exemple.daretbe.storage.ProofContentTypeDetector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class ContributionProofServiceImplTest {

    @TempDir
    Path tempDir;

    @Mock
    private ContributionRepository contributionRepository;

    @Mock
    private ContributionProofRepository proofRepository;

    @Mock
    private ContributionHistoryRepository historyRepository;

    @Mock
    private MembershipRepository membershipRepository;

    @Mock
    private UserRepository userRepository;

    private LocalFileStorage fileStorage;
    private ContributionProofServiceImpl service;

    private User organizer;
    private User owner;
    private Membership organizerMembership;
    private Membership otherMembership;
    private Contribution contribution;

    private static final byte[] VALID_PNG = new byte[] {
        (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00
    };

    @BeforeEach
    void setUp() {
        fileStorage = new LocalFileStorage(new StorageProperties("local", tempDir.toString()));
        Clock clock = Clock.fixed(Instant.parse("2026-12-07T14:00:00Z"), ZoneOffset.UTC);
        service = new ContributionProofServiceImpl(
                contributionRepository,
                proofRepository,
                historyRepository,
                membershipRepository,
                userRepository,
                fileStorage,
                new ProofContentTypeDetector(),
                clock);

        organizer = User.builder().id(1L).fullName("Org").build();
        owner = User.builder().id(2L).fullName("Owner").build();
        DaretGroup group = DaretGroup.builder().id(10L).name("Daret").owner(organizer).build();
        organizerMembership = Membership.builder()
                .id(101L).group(group).user(organizer).role(MembershipRole.ORGANIZER).build();
        Membership ownerMembership = Membership.builder()
                .id(102L).group(group).user(owner).role(MembershipRole.MEMBER).build();
        otherMembership = Membership.builder()
                .id(103L).group(group).user(User.builder().id(3L).build()).role(MembershipRole.MEMBER).build();
        Round round = Round.builder().id(20L).group(group).roundNumber(1).build();

        contribution = Contribution.builder()
                .id(30L)
                .round(round)
                .membership(ownerMembership)
                .status(ContributionStatus.DECLARED)
                .build();
    }

    @Test
    void uploadProof_rejectsWrongOwnerAndConfirmedStatus() {
        MockMultipartFile file = new MockMultipartFile("file", "receipt.png", "image/png", VALID_PNG);
        when(contributionRepository.findWithDetailsById(30L)).thenReturn(Optional.of(contribution));

        assertThatThrownBy(() -> service.uploadProof(30L, file, 1L))
                .isInstanceOf(AccessDeniedException.class);

        contribution.setStatus(ContributionStatus.CONFIRMED);
        assertThatThrownBy(() -> service.uploadProof(30L, file, 2L))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void uploadProof_rejectsFakeExtensionAndOversizedFile() {
        MockMultipartFile fakePng = new MockMultipartFile(
                "file", "malware.png", "image/png", "not-a-png-at-all".getBytes());
        when(contributionRepository.findWithDetailsById(30L)).thenReturn(Optional.of(contribution));

        assertThatThrownBy(() -> service.uploadProof(30L, fakePng, 2L))
                .isInstanceOf(InvalidRequestException.class);

        byte[] oversized = new byte[(5 * 1024 * 1024) + 1];
        MockMultipartFile tooBig = new MockMultipartFile("file", "big.png", "image/png", oversized);
        assertThatThrownBy(() -> service.uploadProof(30L, tooBig, 2L))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void uploadProof_replaceDeletesOldFileAndWritesHistory() throws Exception {
        String oldStored = fileStorage.save(VALID_PNG, ".png");
        ContributionProof existing = ContributionProof.builder()
                .id(1L)
                .contribution(contribution)
                .originalFilename("old.png")
                .storedFilename(oldStored)
                .contentType("image/png")
                .sizeBytes(VALID_PNG.length)
                .uploadedAt(Instant.now())
                .build();

        when(contributionRepository.findWithDetailsById(30L)).thenReturn(Optional.of(contribution));
        when(proofRepository.findByContributionId(30L)).thenReturn(Optional.of(existing));
        when(userRepository.getReferenceById(2L)).thenReturn(owner);

        MockMultipartFile newFile = new MockMultipartFile("file", "new.png", "image/png", VALID_PNG);
        ProofMetadataDto meta = service.uploadProof(30L, newFile, 2L);

        assertThat(meta.filename()).isEqualTo("new.png");
        assertThat(meta.contentType()).isEqualTo("image/png");
        assertThat(Files.exists(tempDir.resolve(oldStored))).isFalse();
        assertThat(Files.exists(tempDir.resolve(existing.getStoredFilename()))).isTrue();
        verify(historyRepository).save(any(ContributionHistory.class));
    }

    @Test
    void downloadProof_allowsOrganizerAndRejectsOtherMember() {
        String stored = fileStorage.save(VALID_PNG, ".png");
        ContributionProof proof = ContributionProof.builder()
                .contribution(contribution)
                .originalFilename("receipt.png")
                .storedFilename(stored)
                .contentType("image/png")
                .sizeBytes(VALID_PNG.length)
                .build();

        when(contributionRepository.findWithDetailsById(30L)).thenReturn(Optional.of(contribution));
        when(proofRepository.findByContributionId(30L)).thenReturn(Optional.of(proof));
        when(membershipRepository.findByGroupIdAndUserId(10L, 1L))
                .thenReturn(Optional.of(organizerMembership));
        when(membershipRepository.findByGroupIdAndUserId(10L, 3L))
                .thenReturn(Optional.of(otherMembership));

        var download = service.downloadProof(30L, 1L);
        assertThat(download.contentType()).isEqualTo("image/png");

        assertThatThrownBy(() -> service.downloadProof(30L, 3L))
                .isInstanceOf(AccessDeniedException.class);
    }
}
