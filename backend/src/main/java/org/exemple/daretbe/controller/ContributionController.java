package org.exemple.daretbe.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.exemple.daretbe.dto.contribution.ContributionResponse;
import org.exemple.daretbe.dto.contribution.DeclareContributionRequest;
import org.exemple.daretbe.dto.contribution.RejectContributionRequest;
import org.exemple.daretbe.security.UserPrincipal;
import org.exemple.daretbe.service.ContributionService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Contributions", description = "Manual contribution declarations, confirmations, and history")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ContributionController {

    private final ContributionService contributionService;

    @Operation(summary = "List all contributions for a round")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Round contributions"),
        @ApiResponse(responseCode = "403", description = "Requester is not a member of the group"),
        @ApiResponse(responseCode = "404", description = "Round not found")
    })
    @GetMapping("/rounds/{roundId}/contributions")
    public ResponseEntity<List<ContributionResponse>> listRoundContributions(
            @PathVariable Long roundId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(contributionService.listRoundContributions(roundId, principal.getId()));
    }

    @Operation(summary = "List the current user's contributions across all rounds of a group")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "User contributions"),
        @ApiResponse(responseCode = "403", description = "Requester is not a member of the group"),
        @ApiResponse(responseCode = "404", description = "Group not found")
    })
    @GetMapping("/groups/{id}/me/contributions")
    public ResponseEntity<List<ContributionResponse>> listMyContributions(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(contributionService.listMyContributions(id, principal.getId()));
    }

    @Operation(summary = "Declare a pending contribution as paid (owner only)")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Contribution declared"),
        @ApiResponse(responseCode = "403", description = "Cannot declare another member's contribution"),
        @ApiResponse(responseCode = "404", description = "Contribution not found"),
        @ApiResponse(responseCode = "409", description = "Invalid status transition")
    })
    @PostMapping("/contributions/{id}/declare")
    public ResponseEntity<ContributionResponse> declareContribution(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) DeclareContributionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                contributionService.declareContribution(id, request, principal.getId()));
    }

    @Operation(summary = "Confirm a PENDING or DECLARED contribution (organizer only)")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Contribution confirmed"),
        @ApiResponse(responseCode = "403", description = "Only the organizer can confirm contributions"),
        @ApiResponse(responseCode = "404", description = "Contribution not found"),
        @ApiResponse(responseCode = "409", description = "Contribution is already confirmed")
    })
    @PostMapping("/contributions/{id}/confirm")
    public ResponseEntity<ContributionResponse> confirmContribution(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(contributionService.confirmContribution(id, principal.getId()));
    }

    @Operation(summary = "Reject a DECLARED contribution back to PENDING with a reason (organizer only)")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Contribution rejected"),
        @ApiResponse(responseCode = "400", description = "Reason is required"),
        @ApiResponse(responseCode = "403", description = "Only the organizer can reject contributions"),
        @ApiResponse(responseCode = "404", description = "Contribution not found"),
        @ApiResponse(responseCode = "409", description = "Only DECLARED contributions can be rejected")
    })
    @PostMapping("/contributions/{id}/reject")
    public ResponseEntity<ContributionResponse> rejectContribution(
            @PathVariable Long id,
            @Valid @RequestBody RejectContributionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                contributionService.rejectContribution(id, request, principal.getId()));
    }
}
