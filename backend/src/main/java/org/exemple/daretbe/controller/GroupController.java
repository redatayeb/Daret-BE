package org.exemple.daretbe.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.exemple.daretbe.dto.group.CreateGroupRequest;
import org.exemple.daretbe.dto.group.GroupResponse;
import org.exemple.daretbe.security.UserPrincipal;
import org.exemple.daretbe.service.DaretGroupService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Tag(name = "Groups", description = "Daret group lifecycle endpoints")
@RestController
@RequestMapping("/api/v1/groups")
@RequiredArgsConstructor
public class GroupController {

    private final DaretGroupService daretGroupService;

    @Operation(summary = "Create a new Daret group")
    @ApiResponse(responseCode = "201", description = "Group created")
    @PostMapping
    public ResponseEntity<GroupResponse> createGroup(
            @Valid @RequestBody CreateGroupRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        GroupResponse created = daretGroupService.createGroup(request, principal.getId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "List Daret groups accessible to the current user")
    @GetMapping
    public ResponseEntity<Page<GroupResponse>> listGroups(
            @AuthenticationPrincipal UserPrincipal principal,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(daretGroupService.listGroups(principal.getId(), pageable));
    }


    @Operation(summary = "Get a Daret group by ID")
    @GetMapping("/{id}")
    public ResponseEntity<GroupResponse> getGroup(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(daretGroupService.getGroup(id, principal.getId()));
    }

    @Operation(summary = "Delete a DRAFT Daret group (organizer only)")
    @ApiResponse(responseCode = "204", description = "Group deleted")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteGroup(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        daretGroupService.deleteGroup(id, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
