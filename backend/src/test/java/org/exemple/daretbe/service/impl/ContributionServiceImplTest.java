package org.exemple.daretbe.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.exemple.daretbe.dto.contribution.ContributionResponse;
import org.exemple.daretbe.dto.contribution.DeclareContributionRequest;
import org.exemple.daretbe.dto.contribution.RejectContributionRequest;
import org.exemple.daretbe.entity.Contribution;
import org.exemple.daretbe.entity.ContributionHistory;
import org.exemple.daretbe.entity.ContributionStatus;
import org.exemple.daretbe.entity.DaretGroup;
import org.exemple.daretbe.entity.Membership;
import org.exemple.daretbe.entity.MembershipRole;
import org.exemple.daretbe.entity.Round;
import org.exemple.daretbe.entity.User;
import org.exemple.daretbe.exception.BusinessRuleException;
import org.exemple.daretbe.mapper.ContributionMapper;
import org.exemple.daretbe.repository.ContributionHistoryRepository;
import org.exemple.daretbe.repository.ContributionProofRepository;
import org.exemple.daretbe.repository.ContributionRepository;
import org.exemple.daretbe.repository.DaretGroupRepository;
import org.exemple.daretbe.repository.MembershipRepository;
import org.exemple.daretbe.repository.RoundRepository;
import org.exemple.daretbe.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class ContributionServiceImplTest {

    @Mock
    private ContributionRepository contributionRepository;

    @Mock
    private ContributionProofRepository contributionProofRepository;

    @Mock
    private ContributionHistoryRepository contributionHistoryRepository;

    @Mock
    private RoundRepository roundRepository;

    @Mock
    private DaretGroupRepository daretGroupRepository;

    @Mock
    private MembershipRepository membershipRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ContributionMapper contributionMapper;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private Clock fixedClock;
    private ContributionServiceImpl service;

    private User organizerUser;
    private User memberUser;
    private Membership organizerMembership;
    private Membership memberMembership;
    private Round round;
    private Contribution contribution;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);
        service = new ContributionServiceImpl(
                contributionRepository,
                contributionProofRepository,
                contributionHistoryRepository,
                roundRepository,
                daretGroupRepository,
                membershipRepository,
                userRepository,
                contributionMapper,
                fixedClock,
                eventPublisher);

        organizerUser = User.builder().id(1L).fullName("Organizer").email("org@example.com").build();
        memberUser = User.builder().id(2L).fullName("Member").email("mem@example.com").build();

        DaretGroup group = DaretGroup.builder().id(10L).name("Test Daret").owner(organizerUser).build();
        organizerMembership = Membership.builder()
                .id(101L).group(group).user(organizerUser).role(MembershipRole.ORGANIZER).payoutOrder(1).build();
        memberMembership = Membership.builder()
                .id(102L).group(group).user(memberUser).role(MembershipRole.MEMBER).payoutOrder(2).build();

        round = Round.builder()
                .id(20L)
                .group(group)
                .roundNumber(1)
                .dueDate(LocalDate.of(2026, 12, 5))
                .payoutAmount(new BigDecimal("2000.00"))
                .build();

        contribution = Contribution.builder()
                .id(30L)
                .round(round)
                .membership(memberMembership)
                .amount(new BigDecimal("1000.00"))
                .status(ContributionStatus.PENDING)
                .build();
    }

    @Test
    void declareContribution_pendingToDeclared_writesHistory() {
        when(contributionRepository.findWithDetailsById(30L)).thenReturn(Optional.of(contribution));
        when(contributionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(userRepository.getReferenceById(2L)).thenReturn(memberUser);
        when(contributionMapper.toResponse(any(), eq(true))).thenReturn(
                new ContributionResponse(30L, 20L, 1, round.getDueDate(), null, contribution.getAmount(),
                        ContributionStatus.DECLARED, true, "Paid via bank", LocalDate.of(2026, 12, 9), null, null));

        ContributionResponse response = service.declareContribution(
                30L, new DeclareContributionRequest("Paid via bank", LocalDate.of(2026, 12, 9)), 2L);

        assertThat(response.status()).isEqualTo(ContributionStatus.DECLARED);
        assertThat(response.late()).isTrue();

        ArgumentCaptor<ContributionHistory> historyCaptor = ArgumentCaptor.forClass(ContributionHistory.class);
        verify(contributionHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getFromStatus()).isEqualTo(ContributionStatus.PENDING);
        assertThat(historyCaptor.getValue().getToStatus()).isEqualTo(ContributionStatus.DECLARED);
    }

    @Test
    void declareContribution_rejectsOtherMembersAndInvalidTransitions() {
        when(contributionRepository.findWithDetailsById(30L)).thenReturn(Optional.of(contribution));

        assertThatThrownBy(() -> service.declareContribution(30L, null, 1L))
                .isInstanceOf(AccessDeniedException.class);

        contribution.setStatus(ContributionStatus.DECLARED);
        assertThatThrownBy(() -> service.declareContribution(30L, null, 2L))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void confirmContribution_fromPendingOrDeclared_succeedsForOrganizerOnly() {
        when(contributionRepository.findWithDetailsById(30L)).thenReturn(Optional.of(contribution));
        when(membershipRepository.findByGroupIdAndUserId(10L, 2L)).thenReturn(Optional.of(memberMembership));

        assertThatThrownBy(() -> service.confirmContribution(30L, 2L))
                .isInstanceOf(AccessDeniedException.class);

        when(membershipRepository.findByGroupIdAndUserId(10L, 1L)).thenReturn(Optional.of(organizerMembership));
        when(userRepository.findById(1L)).thenReturn(Optional.of(organizerUser));
        when(userRepository.getReferenceById(1L)).thenReturn(organizerUser);
        when(contributionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(contributionMapper.toResponse(any(), eq(false))).thenReturn(
                new ContributionResponse(30L, 20L, 1, round.getDueDate(), null, contribution.getAmount(),
                        ContributionStatus.CONFIRMED, false, null, LocalDate.of(2026, 12, 10), Instant.now(fixedClock), null));

        ContributionResponse response = service.confirmContribution(30L, 1L);
        assertThat(response.status()).isEqualTo(ContributionStatus.CONFIRMED);
        assertThat(response.late()).isFalse();

        assertThatThrownBy(() -> service.confirmContribution(30L, 1L))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void rejectContribution_onlyFromDeclared_recordsReason() {
        when(contributionRepository.findWithDetailsById(30L)).thenReturn(Optional.of(contribution));
        when(membershipRepository.findByGroupIdAndUserId(10L, 1L)).thenReturn(Optional.of(organizerMembership));

        assertThatThrownBy(() -> service.rejectContribution(30L, new RejectContributionRequest("No receipt"), 1L))
                .isInstanceOf(BusinessRuleException.class);

        contribution.setStatus(ContributionStatus.DECLARED);
        when(userRepository.getReferenceById(1L)).thenReturn(organizerUser);
        when(contributionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(contributionMapper.toResponse(any(), eq(true))).thenReturn(
                new ContributionResponse(30L, 20L, 1, round.getDueDate(), null, contribution.getAmount(),
                        ContributionStatus.PENDING, true, null, null, null, null));

        ContributionResponse response = service.rejectContribution(
                30L, new RejectContributionRequest("No receipt"), 1L);

        assertThat(response.status()).isEqualTo(ContributionStatus.PENDING);
        ArgumentCaptor<ContributionHistory> historyCaptor = ArgumentCaptor.forClass(ContributionHistory.class);
        verify(contributionHistoryRepository).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getReason()).isEqualTo("No receipt");
    }

    @Test
    void listRoundContributions_computesLateFlagFromClock() {
        Contribution confirmed = Contribution.builder()
                .id(31L).round(round).membership(organizerMembership)
                .amount(new BigDecimal("1000.00")).status(ContributionStatus.CONFIRMED).build();

        when(roundRepository.findById(20L)).thenReturn(Optional.of(round));
        when(membershipRepository.existsByGroupIdAndUserId(10L, 1L)).thenReturn(true);
        when(contributionRepository.findAllWithMemberByRoundIdOrderByMembershipPayoutOrderAsc(20L))
                .thenReturn(List.of(confirmed, contribution));

        service.listRoundContributions(20L, 1L);

        verify(contributionMapper).toResponse(confirmed, false, null);
        verify(contributionMapper).toResponse(contribution, true, null);
    }
}
