package org.exemple.daretbe.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import org.exemple.daretbe.dto.group.GroupResponse;
import org.exemple.daretbe.entity.DaretGroup;
import org.exemple.daretbe.entity.GroupStatus;
import org.exemple.daretbe.entity.Membership;
import org.exemple.daretbe.entity.MembershipRole;
import org.exemple.daretbe.entity.User;
import org.exemple.daretbe.entity.UserRole;
import org.exemple.daretbe.exception.BusinessRuleException;
import org.exemple.daretbe.exception.DuplicateResourceException;
import org.exemple.daretbe.mapper.DaretGroupMapper;
import org.exemple.daretbe.mapper.MembershipMapper;
import org.exemple.daretbe.repository.DaretGroupRepository;
import org.exemple.daretbe.repository.MembershipRepository;
import org.exemple.daretbe.repository.UserRepository;
import org.exemple.daretbe.service.InviteCodeGenerator;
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
class MembershipServiceImplTest {

    @Mock
    private DaretGroupRepository daretGroupRepository;

    @Mock
    private MembershipRepository membershipRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private DaretGroupMapper daretGroupMapper;

    @Mock
    private MembershipMapper membershipMapper;

    @Mock
    private InviteCodeGenerator inviteCodeGenerator;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private MembershipServiceImpl membershipService;

    private User organizer;
    private User memberUser;
    private DaretGroup draftGroup;

    @BeforeEach
    void setUp() {
        organizer = User.builder()
                .id(1L)
                .fullName("Amina Organizer")
                .email("amina@example.com")
                .passwordHash("hashed")
                .role(UserRole.USER)
                .build();

        memberUser = User.builder()
                .id(2L)
                .fullName("Karim Member")
                .email("karim@example.com")
                .passwordHash("hashed")
                .role(UserRole.USER)
                .build();

        draftGroup = DaretGroup.builder()
                .id(10L)
                .name("Family Daret")
                .monthlyAmount(new BigDecimal("1000.00"))
                .maxMembers(3)
                .status(GroupStatus.DRAFT)
                .inviteCode("CODE1234")
                .owner(organizer)
                .build();
    }

    @Test
    void joinGroup_succeedsWhenDraftAndNotFull() {
        GroupResponse expected = new GroupResponse(
                10L, "Family Daret", null, new BigDecimal("1000.00"), 3,
                GroupStatus.DRAFT, null, "CODE1234", 1L, "Amina Organizer", null, null);

        when(daretGroupRepository.findWithOwnerByInviteCode("CODE1234"))
                .thenReturn(Optional.of(draftGroup));
        when(membershipRepository.existsByGroupIdAndUserId(10L, 2L)).thenReturn(false);
        when(membershipRepository.countByGroupId(10L)).thenReturn(1L);
        when(userRepository.findById(2L)).thenReturn(Optional.of(memberUser));
        when(membershipRepository.findMaxPayoutOrderByGroupId(10L)).thenReturn(1);
        when(daretGroupMapper.toResponse(draftGroup)).thenReturn(expected);

        GroupResponse result = membershipService.joinGroup("CODE1234", 2L);

        assertThat(result).isEqualTo(expected);
        ArgumentCaptor<Membership> captor = ArgumentCaptor.forClass(Membership.class);
        verify(membershipRepository).save(captor.capture());
        assertThat(captor.getValue().getRole()).isEqualTo(MembershipRole.MEMBER);
        assertThat(captor.getValue().getPayoutOrder()).isEqualTo(2);
    }

    @Test
    void joinGroup_rejectsFullGroup() {
        when(daretGroupRepository.findWithOwnerByInviteCode("CODE1234"))
                .thenReturn(Optional.of(draftGroup));
        when(membershipRepository.existsByGroupIdAndUserId(10L, 2L)).thenReturn(false);
        when(membershipRepository.countByGroupId(10L)).thenReturn(3L);

        assertThatThrownBy(() -> membershipService.joinGroup("CODE1234", 2L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("full");
    }

    @Test
    void joinGroup_rejectsDuplicateJoin() {
        when(daretGroupRepository.findWithOwnerByInviteCode("CODE1234"))
                .thenReturn(Optional.of(draftGroup));
        when(membershipRepository.existsByGroupIdAndUserId(10L, 2L)).thenReturn(true);

        assertThatThrownBy(() -> membershipService.joinGroup("CODE1234", 2L))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void joinGroup_rejectsNonDraftGroup() {
        draftGroup.setStatus(GroupStatus.ACTIVE);
        when(daretGroupRepository.findWithOwnerByInviteCode("CODE1234"))
                .thenReturn(Optional.of(draftGroup));

        assertThatThrownBy(() -> membershipService.joinGroup("CODE1234", 2L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("DRAFT");
    }

    @Test
    void leaveGroup_rejectsOrganizerLeaving() {
        Membership organizerMembership = Membership.builder()
                .id(100L)
                .group(draftGroup)
                .user(organizer)
                .role(MembershipRole.ORGANIZER)
                .payoutOrder(1)
                .build();

        when(daretGroupRepository.findById(10L)).thenReturn(Optional.of(draftGroup));
        when(membershipRepository.findByGroupIdAndUserId(10L, 1L))
                .thenReturn(Optional.of(organizerMembership));

        assertThatThrownBy(() -> membershipService.leaveGroup(10L, 1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("organizer");
    }

    @Test
    void removeMember_rejectsNonOrganizer() {
        Membership memberMembership = Membership.builder()
                .id(101L)
                .group(draftGroup)
                .user(memberUser)
                .role(MembershipRole.MEMBER)
                .payoutOrder(2)
                .build();

        when(daretGroupRepository.findById(10L)).thenReturn(Optional.of(draftGroup));
        when(membershipRepository.findByGroupIdAndUserId(10L, 2L))
                .thenReturn(Optional.of(memberMembership));

        assertThatThrownBy(() -> membershipService.removeMember(10L, 3L, 2L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void regenerateInviteCode_rejectsNonOrganizer() {
        Membership memberMembership = Membership.builder()
                .id(101L)
                .group(draftGroup)
                .user(memberUser)
                .role(MembershipRole.MEMBER)
                .payoutOrder(2)
                .build();

        when(daretGroupRepository.findById(10L)).thenReturn(Optional.of(draftGroup));
        when(membershipRepository.findByGroupIdAndUserId(10L, 2L))
                .thenReturn(Optional.of(memberMembership));

        assertThatThrownBy(() -> membershipService.regenerateInviteCode(10L, 2L))
                .isInstanceOf(AccessDeniedException.class);
    }
}
