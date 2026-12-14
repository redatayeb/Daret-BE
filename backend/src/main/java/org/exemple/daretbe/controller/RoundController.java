package org.exemple.daretbe.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.exemple.daretbe.dto.round.RoundResponse;
import org.exemple.daretbe.dto.round.StartGroupRequest;
import org.exemple.daretbe.security.UserPrincipal;
import org.exemple.daretbe.service.RoundService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Rounds", description = "Start Daret groups, view schedules, and close rounds")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class RoundController {

    private final RoundService roundService;

    @Operation(summary = "Start a DRAFT Daret group and generate rounds and contributions (organizer only)")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Group started and rounds generated"),
        @ApiResponse(responseCode = "400", description = "Invalid manual payout order or start date in the past"),
        @ApiResponse(responseCode = "403", description = "Only the organizer can start the group"),
        @ApiResponse(responseCode = "404", description = "Group not found"),
        @ApiResponse(responseCode = "409", description = "Group is not DRAFT or has fewer than 2 members")
    })
    @PostMapping("/groups/{id}/start")
    public ResponseEntity<List<RoundResponse>> startGroup(
            @PathVariable Long id,
            @Valid @RequestBody StartGroupRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(roundService.startGroup(id, request, principal.getId()));
    }

    @Operation(summary = "List all rounds for a Daret group")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Ordered list of rounds"),
        @ApiResponse(responseCode = "403", description = "Requester is not a member of the group"),
        @ApiResponse(responseCode = "404", description = "Group not found")
    })
    @GetMapping("/groups/{id}/rounds")
    public ResponseEntity<List<RoundResponse>> listRounds(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(roundService.listRounds(id, principal.getId()));
    }

    @Operation(summary = "Get the current active round for a Daret group")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Current round"),
        @ApiResponse(responseCode = "403", description = "Requester is not a member of the group"),
        @ApiResponse(responseCode = "404", description = "Group or current round not found")
    })
    @GetMapping("/groups/{id}/rounds/current")
    public ResponseEntity<RoundResponse> getCurrentRound(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(roundService.getCurrentRound(id, principal.getId()));
    }

    @Operation(summary = "Close the current round once all contributions are confirmed (organizer only)")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Round closed"),
        @ApiResponse(responseCode = "403", description = "Only the organizer can close a round"),
        @ApiResponse(responseCode = "404", description = "Round not found"),
        @ApiResponse(responseCode = "409", description = "Round already closed, not current, or has unconfirmed contributions")
    })
    @PostMapping("/rounds/{id}/close")
    public ResponseEntity<RoundResponse> closeRound(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(roundService.closeRound(id, principal.getId()));
    }
}
