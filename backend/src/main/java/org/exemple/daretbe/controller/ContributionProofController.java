package org.exemple.daretbe.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.exemple.daretbe.dto.contribution.ProofMetadataDto;
import org.exemple.daretbe.security.UserPrincipal;
import org.exemple.daretbe.service.ContributionProofService;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "Contribution Proofs", description = "Upload, view, and delete payment proofs")
@RestController
@RequestMapping("/api/v1/contributions/{id}/proof")
@RequiredArgsConstructor
public class ContributionProofController {

    private final ContributionProofService proofService;

    @Operation(summary = "Upload or replace a payment proof (owner only, PENDING or DECLARED)")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Proof uploaded"),
        @ApiResponse(responseCode = "400", description = "Invalid file type or empty file"),
        @ApiResponse(responseCode = "403", description = "Only the contribution owner can upload a proof"),
        @ApiResponse(responseCode = "404", description = "Contribution not found"),
        @ApiResponse(responseCode = "409", description = "Contribution is already confirmed"),
        @ApiResponse(responseCode = "413", description = "File exceeds 5 MB")
    })
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProofMetadataDto> uploadProof(
            @PathVariable Long id,
            @Parameter(
                            description = "JPEG, PNG, WEBP, or PDF file (max 5 MB)",
                            content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE))
                    @RequestParam("file")
                    MultipartFile file,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(proofService.uploadProof(id, file, principal.getId()));
    }

    @Operation(summary = "Download/stream payment proof (owner or group organizer only)")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Proof file stream"),
        @ApiResponse(responseCode = "403", description = "Only owner or organizer can access the proof"),
        @ApiResponse(responseCode = "404", description = "Contribution or proof not found")
    })
    @GetMapping
    public ResponseEntity<Resource> downloadProof(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        var download = proofService.downloadProof(id, principal.getId());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(download.contentType()));
        headers.setContentLength(download.sizeBytes());
        headers.setContentDisposition(
                ContentDisposition.inline().filename(download.filename()).build());
        headers.setCacheControl(CacheControl.noStore().cachePrivate());
        headers.set("X-Content-Type-Options", "nosniff");
        return ResponseEntity.ok().headers(headers).body(download.resource());
    }

    @Operation(summary = "Get payment proof metadata (owner or group organizer only)")
    @GetMapping("/metadata")
    public ResponseEntity<ProofMetadataDto> getMetadata(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(proofService.getMetadata(id, principal.getId()));
    }

    @Operation(summary = "Delete a payment proof (owner only, PENDING or DECLARED)")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Proof deleted"),
        @ApiResponse(responseCode = "403", description = "Only the contribution owner can delete a proof"),
        @ApiResponse(responseCode = "404", description = "Contribution or proof not found"),
        @ApiResponse(responseCode = "409", description = "Contribution is already confirmed")
    })
    @DeleteMapping
    public ResponseEntity<Void> deleteProof(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        proofService.deleteProof(id, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
