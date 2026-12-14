package org.exemple.daretbe.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.exemple.daretbe.dto.group.CreateGroupRequest;
import org.exemple.daretbe.dto.group.GroupResponse;
import org.exemple.daretbe.entity.DaretGroup;
import org.exemple.daretbe.entity.GroupStatus;
import org.exemple.daretbe.entity.Membership;
import org.exemple.daretbe.entity.MembershipRole;
import org.exemple.daretbe.entity.User;
import org.exemple.daretbe.entity.UserRole;
import org.exemple.daretbe.exception.BusinessRuleException;
import org.exemple.daretbe.exception.ResourceNotFoundException;
import org.exemple.daretbe.mapper.DaretGroupMapper;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class DaretGroupServiceImplTest {

    @Mock
    private DaretGroupRepository daretGroupRepository;

    @Mock
    private MembershipRepository membershipRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private DaretGroupMapper daretGroupMapper;

    @Mock
    private InviteCodeGenerator inviteCodeGenerator;

    @InjectMocks
    private DaretGroupServiceImpl daretGroupService;

    private User owner;
    private DaretGroup group;
    private GroupResponse groupResponse;

    @BeforeEach
    void setUp() {
        owner = User.builder()
                .id(1L)
                .fullName("Amina El Amrani")
                .email("amina@example.com")
                .passwordHash("hashed")
                .role(UserRole.USER)
                .build();

        group = DaretGroup.builder()
                .id(10L)
                .name("Family Daret")
                .description("Monthly savings")
                .monthlyAmount(new BigDecimal("1000.00"))
                .maxMembers(6)
                .status(GroupStatus.DRAFT)
                .startDate(LocalDate.of(2026, 12, 1))
                .inviteCode("AbC123xy")
                .owner(owner)
                .build();

        groupResponse = new GroupResponse(
                10L,
                "Family Daret",
                "Monthly savings",
                new BigDecimal("1000.00"),
                6,
                GroupStatus.DRAFT,
                LocalDate.of(2026, 12, 1),
                "AbC123xy",
                1L,
                "Amina El Amrani",
                Instant.now(),
                Instant.now());
    }

    @Test
    void createGroup_persistsGroupAndOwnerMembership() {
        CreateGroupRequest request = new CreateGroupRequest(
                "  Family Daret  ",
                "Monthly savings",
                new BigDecimal("1000.00"),
                6,
                LocalDate.of(2026, 12, 1));

        when(userRepository.findById(1L)).thenReturn(Optional.of(owner));
        when(inviteCodeGenerator.generateUniqueCode()).thenReturn("AbC123xy");
        when(daretGroupRepository.save(any(DaretGroup.class))).thenReturn(group);
        when(daretGroupMapper.toResponse(group)).thenReturn(groupResponse);

        GroupResponse result = daretGroupService.createGroup(request, 1L);

        assertThat(result).isEqualTo(groupResponse);

        ArgumentCaptor<Membership> membershipCaptor = ArgumentCaptor.forClass(Membership.class);
        verify(membershipRepository).save(membershipCaptor.capture());
        Membership savedMembership = membershipCaptor.getValue();
        assertThat(savedMembership.getGroup()).isEqualTo(group);
        assertThat(savedMembership.getUser()).isEqualTo(owner);
        assertThat(savedMembership.getPayoutOrder()).isEqualTo(1);
        assertThat(savedMembership.getRole()).isEqualTo(MembershipRole.ORGANIZER);
    }

    @Test
    void createGroup_throwsWhenOwnerNotFound() {
        CreateGroupRequest request = new CreateGroupRequest(
                "Family Daret", null, new BigDecimal("500.00"), 4, null);
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> daretGroupService.createGroup(request, 99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void listGroups_returnsMappedPage() {
        Pageable pageable = PageRequest.of(0, 20);
        Page<DaretGroup> page = new PageImpl<>(List.of(group), pageable, 1);

        when(daretGroupRepository.findAllAccessibleByUser(1L, pageable)).thenReturn(page);
        when(daretGroupMapper.toResponse(group)).thenReturn(groupResponse);

        Page<GroupResponse> result = daretGroupService.listGroups(1L, pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).containsExactly(groupResponse);
    }

    @Test
    void getGroup_returnsGroupForOwner() {
        when(daretGroupRepository.findWithOwnerById(10L)).thenReturn(Optional.of(group));
        when(daretGroupMapper.toResponse(group)).thenReturn(groupResponse);

        GroupResponse result = daretGroupService.getGroup(10L, 1L);

        assertThat(result).isEqualTo(groupResponse);
    }

    @Test
    void getGroup_returnsGroupForMember() {
        when(daretGroupRepository.findWithOwnerById(10L)).thenReturn(Optional.of(group));
        when(membershipRepository.existsByGroupIdAndUserId(10L, 2L)).thenReturn(true);
        when(daretGroupMapper.toResponse(group)).thenReturn(groupResponse);

        GroupResponse result = daretGroupService.getGroup(10L, 2L);

        assertThat(result).isEqualTo(groupResponse);
    }

    @Test
    void getGroup_throwsAccessDeniedForNonMember() {
        when(daretGroupRepository.findWithOwnerById(10L)).thenReturn(Optional.of(group));
        when(membershipRepository.existsByGroupIdAndUserId(10L, 3L)).thenReturn(false);

        assertThatThrownBy(() -> daretGroupService.getGroup(10L, 3L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void getGroup_throwsNotFoundWhenMissing() {
        when(daretGroupRepository.findWithOwnerById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> daretGroupService.getGroup(404L, 1L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteGroup_deletesDraftGroupForOrganizer() {
        when(daretGroupRepository.findWithOwnerById(10L)).thenReturn(Optional.of(group));

        daretGroupService.deleteGroup(10L, 1L);

        verify(daretGroupRepository).delete(group);
    }

    @Test
    void deleteGroup_throwsAccessDeniedForNonOrganizer() {
        when(daretGroupRepository.findWithOwnerById(10L)).thenReturn(Optional.of(group));

        assertThatThrownBy(() -> daretGroupService.deleteGroup(10L, 2L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void deleteGroup_throwsBusinessRuleWhenNotDraft() {
        group.setStatus(GroupStatus.ACTIVE);
        when(daretGroupRepository.findWithOwnerById(10L)).thenReturn(Optional.of(group));

        assertThatThrownBy(() -> daretGroupService.deleteGroup(10L, 1L))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void deleteGroup_throwsNotFoundWhenMissing() {
        when(daretGroupRepository.findWithOwnerById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> daretGroupService.deleteGroup(404L, 1L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
