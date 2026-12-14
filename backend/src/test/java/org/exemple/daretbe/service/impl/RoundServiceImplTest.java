package org.exemple.daretbe.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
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
import org.exemple.daretbe.entity.User;
import org.exemple.daretbe.exception.BusinessRuleException;
import org.exemple.daretbe.exception.InvalidRequestException;
import org.exemple.daretbe.mapper.RoundMapper;
import org.exemple.daretbe.repository.ContributionRepository;
import org.exemple.daretbe.repository.DaretGroupRepository;
import org.exemple.daretbe.repository.MembershipRepository;
import org.exemple.daretbe.repository.RoundRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class RoundServiceImplTest {

    @Mock
    private DaretGroupRepository daretGroupRepository;

    @Mock
    private MembershipRepository membershipRepository;

    @Mock
    private RoundRepository roundRepository;

    @Mock
    private ContributionRepository contributionRepository;

    @Mock
    private RoundMapper roundMapper;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private RoundServiceImpl roundService;

    private DaretGroup group;
    private Membership m1;
    private Membership m2;
    private Membership m3;

    @BeforeEach
    void setUp() {
        User u1 = User.builder().id(1L).fullName("Amina").email("a@example.com").build();
        User u2 = User.builder().id(2L).fullName("Karim").email("k@example.com").build();
        User u3 = User.builder().id(3L).fullName("Sara").email("s@example.com").build();

        group = DaretGroup.builder()
                .id(10L)
                .name("Monthly Circle")
                .monthlyAmount(new BigDecimal("1000.00"))
                .maxMembers(3)
                .status(GroupStatus.DRAFT)
                .startDate(LocalDate.of(2027, 1, 31))
                .inviteCode("AbC123xy")
                .owner(u1)
                .build();

        m1 = Membership.builder().id(101L).group(group).user(u1).role(MembershipRole.ORGANIZER).payoutOrder(1).build();
        m2 = Membership.builder().id(102L).group(group).user(u2).role(MembershipRole.MEMBER).payoutOrder(2).build();
        m3 = Membership.builder().id(103L).group(group).user(u3).role(MembershipRole.MEMBER).payoutOrder(3).build();
    }

    @Test
    void startGroup_manualOrder_generatesMonthEndDatesAndContributions() {
        StartGroupRequest request = new StartGroupRequest(PayoutOrderMode.MANUAL, List.of(103L, 101L, 102L));

        when(daretGroupRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(group));
        when(membershipRepository.findByGroupIdAndUserId(10L, 1L)).thenReturn(Optional.of(m1));
        when(membershipRepository.findAllWithUserByGroupIdOrderByPayoutOrderAsc(10L))
                .thenReturn(List.of(m1, m2, m3));
        when(roundRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        when(roundMapper.toResponse(any(Round.class))).thenAnswer(invocation -> {
            Round r = invocation.getArgument(0);
            return new RoundResponse(
                    r.getId(), r.getRoundNumber(), r.getDueDate(), r.getStatus(), r.getPayoutAmount(), null, null);
        });

        List<RoundResponse> result = roundService.startGroup(10L, request, 1L);

        assertThat(group.getStatus()).isEqualTo(GroupStatus.ACTIVE);
        assertThat(result).hasSize(3);
        assertThat(result.get(0).dueDate()).isEqualTo(LocalDate.of(2027, 1, 31));
        assertThat(result.get(1).dueDate()).isEqualTo(LocalDate.of(2027, 2, 28));
        assertThat(result.get(2).dueDate()).isEqualTo(LocalDate.of(2027, 3, 31));
        assertThat(result.get(0).status()).isEqualTo(RoundStatus.CURRENT);
        assertThat(result.get(1).status()).isEqualTo(RoundStatus.UPCOMING);
        assertThat(result.get(0).expectedAmount()).isEqualByComparingTo("3000.00");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Round>> roundsCaptor = ArgumentCaptor.forClass(List.class);
        verify(roundRepository).saveAll(roundsCaptor.capture());
        assertThat(roundsCaptor.getValue().get(0).getBeneficiaryMembership().getId()).isEqualTo(103L);
        assertThat(roundsCaptor.getValue().get(1).getBeneficiaryMembership().getId()).isEqualTo(101L);
        assertThat(roundsCaptor.getValue().get(2).getBeneficiaryMembership().getId()).isEqualTo(102L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Contribution>> contribCaptor = ArgumentCaptor.forClass(List.class);
        verify(contributionRepository).saveAll(contribCaptor.capture());
        assertThat(contribCaptor.getValue()).hasSize(9);
        assertThat(contribCaptor.getValue())
                .allMatch(c -> c.getStatus() == ContributionStatus.PENDING
                        && c.getAmount().compareTo(new BigDecimal("1000.00")) == 0);
    }

    @Test
    void startGroup_manualOrder_rejectsDuplicateOrMissingMembers() {
        StartGroupRequest duplicate = new StartGroupRequest(PayoutOrderMode.MANUAL, List.of(101L, 101L, 102L));

        when(daretGroupRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(group));
        when(membershipRepository.findByGroupIdAndUserId(10L, 1L)).thenReturn(Optional.of(m1));
        when(membershipRepository.findAllWithUserByGroupIdOrderByPayoutOrderAsc(10L))
                .thenReturn(List.of(m1, m2, m3));

        assertThatThrownBy(() -> roundService.startGroup(10L, duplicate, 1L))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("duplicate");
    }

    @Test
    void startGroup_rejectsDoubleStart() {
        group.setStatus(GroupStatus.ACTIVE);
        when(daretGroupRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(group));
        when(membershipRepository.findByGroupIdAndUserId(10L, 1L)).thenReturn(Optional.of(m1));

        assertThatThrownBy(() -> roundService.startGroup(10L, new StartGroupRequest(PayoutOrderMode.RANDOM, null), 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("DRAFT");
    }

    @Test
    void startGroup_rejectsNonOrganizer() {
        when(daretGroupRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(group));
        when(membershipRepository.findByGroupIdAndUserId(10L, 2L)).thenReturn(Optional.of(m2));

        assertThatThrownBy(() -> roundService.startGroup(10L, new StartGroupRequest(PayoutOrderMode.RANDOM, null), 2L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void startGroup_rejectsTooFewMembers() {
        when(daretGroupRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(group));
        when(membershipRepository.findByGroupIdAndUserId(10L, 1L)).thenReturn(Optional.of(m1));
        when(membershipRepository.findAllWithUserByGroupIdOrderByPayoutOrderAsc(10L))
                .thenReturn(List.of(m1));

        assertThatThrownBy(() -> roundService.startGroup(10L, new StartGroupRequest(PayoutOrderMode.RANDOM, null), 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("At least 2 members");
    }

    @Test
    void startGroup_rejectsPastStartDate() {
        group.setStartDate(LocalDate.now().minusDays(1));
        when(daretGroupRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(group));
        when(membershipRepository.findByGroupIdAndUserId(10L, 1L)).thenReturn(Optional.of(m1));
        when(membershipRepository.findAllWithUserByGroupIdOrderByPayoutOrderAsc(10L))
                .thenReturn(List.of(m1, m2));

        assertThatThrownBy(() -> roundService.startGroup(10L, new StartGroupRequest(PayoutOrderMode.RANDOM, null), 1L))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("today or in the future");
    }
}
