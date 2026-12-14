package org.exemple.daretbe.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.exemple.daretbe.dto.group.GroupResponse;
import org.exemple.daretbe.dto.membership.InviteCodeResponse;
import org.exemple.daretbe.dto.membership.JoinGroupRequest;
import org.exemple.daretbe.dto.membership.MemberResponse;
import org.exemple.daretbe.dto.membership.MyGroupResponse;
import org.exemple.daretbe.security.UserPrincipal;
import org.exemple.daretbe.service.MembershipService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Memberships", description = "Daret group memberships and invite code management")
@RestController
@RequestMapping("/api/v1/groups")
@RequiredArgsConstructor
public class MembershipController {

    private final MembershipService membershipService;

    @Operation(summary = "Join a Daret group using an invite code")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Joined the group"),
        @ApiResponse(responseCode = "404", description = "Invalid invite code"),
        @ApiResponse(responseCode = "409", description = "Group is full, not DRAFT, or already a member")
    })
    @PostMapping("/join")
    public ResponseEntity<GroupResponse> joinGroup(
            @Valid @RequestBody JoinGroupRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(membershipService.joinGroup(request.inviteCode(), principal.getId()));
    }

    @Operation(summary = "List groups where the current user is a member, including their role")
    @ApiResponse(responseCode = "200", description = "List of groups with membership role")
    @GetMapping("/mine")
    public ResponseEntity<List<MyGroupResponse>> listMyGroups(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(membershipService.listMyGroups(principal.getId()));
    }

    @Operation(summary = "List members of a Daret group")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Group members ordered by payout order"),
        @ApiResponse(responseCode = "403", description = "Requester is not a member of the group"),
        @ApiResponse(responseCode = "404", description = "Group not found")
    })
    @GetMapping("/{id}/members")
    public ResponseEntity<List<MemberResponse>> listMembers(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(membershipService.listMembers(id, principal.getId()));
    }

    @Operation(summary = "Leave a Daret group (members only, while DRAFT)")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Left the group"),
        @ApiResponse(responseCode = "404", description = "Group or membership not found"),
        @ApiResponse(responseCode = "409", description = "Organizer cannot leave or group is not DRAFT")
    })
    @DeleteMapping("/{id}/members/me")
    public ResponseEntity<Void> leaveGroup(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        membershipService.leaveGroup(id, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Remove a member from a Daret group (organizer only, while DRAFT)")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Member removed"),
        @ApiResponse(responseCode = "403", description = "Only the organizer can remove members"),
        @ApiResponse(responseCode = "404", description = "Group or member not found"),
        @ApiResponse(responseCode = "409", description = "Group is not DRAFT")
    })
    @DeleteMapping("/{id}/members/{userId}")
    public ResponseEntity<Void> removeMember(
            @PathVariable Long id,
            @PathVariable Long userId,
            @AuthenticationPrincipal UserPrincipal principal) {
        membershipService.removeMember(id, userId, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Regenerate the group's invite code (organizer only)")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "New invite code generated"),
        @ApiResponse(responseCode = "403", description = "Only the organizer can regenerate the invite code"),
        @ApiResponse(responseCode = "404", description = "Group not found")
    })
    @PostMapping("/{id}/invite-code/regenerate")
    public ResponseEntity<InviteCodeResponse> regenerateInviteCode(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(membershipService.regenerateInviteCode(id, principal.getId()));
    }
}
