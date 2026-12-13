package com.travelmate.controller;

import com.travelmate.dto.GroupDtos.*;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.GroupService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Group travel")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class GroupController {
    private final GroupService service;

    @GetMapping("/trips/{tripId}/members")
    public List<MemberDto> members(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId) {
        return service.members(tripId, user);
    }

    @PatchMapping("/trips/{tripId}/members/{memberId}")
    public MemberDto updateRole(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId,
                                @PathVariable Long memberId, @Valid @RequestBody UpdateMemberRoleRequest req) {
        return service.updateRole(tripId, memberId, req.role(), user);
    }

    @DeleteMapping("/trips/{tripId}/members/{memberId}")
    public ResponseEntity<Void> remove(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId,
                                       @PathVariable Long memberId) {
        service.removeMember(tripId, memberId, user);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/trips/{tripId}/invitations")
    public List<InvitationDto> invitations(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId) {
        return service.invitations(tripId, user);
    }

    @PostMapping("/trips/{tripId}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public InvitationDto invite(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId,
                                @Valid @RequestBody InvitationRequest req) {
        return service.invite(tripId, req, user);
    }

    @DeleteMapping("/trips/{tripId}/invitations/{invitationId}")
    public ResponseEntity<Void> cancelInvitation(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId,
                                                 @PathVariable Long invitationId) {
        service.cancelInvitation(tripId, invitationId, user);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/invitations")
    public List<InvitationDto> mine(@AuthenticationPrincipal UserPrincipal user) {
        return service.myInvitations(user);
    }

    @PostMapping("/invitations/{id}/accept")
    public InvitationDto accept(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return service.respond(id, true, user);
    }

    @PostMapping("/invitations/{id}/reject")
    public InvitationDto reject(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return service.respond(id, false, user);
    }

    @GetMapping("/trips/{tripId}/comments")
    public List<CommentDto> comments(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId) {
        return service.comments(tripId, user);
    }

    @PostMapping("/trips/{tripId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentDto comment(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId,
                              @Valid @RequestBody CommentRequest req) {
        return service.addComment(tripId, req, user);
    }

    @DeleteMapping("/trips/{tripId}/comments/{commentId}")
    public ResponseEntity<Void> deleteComment(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long tripId,
                                              @PathVariable Long commentId) {
        service.deleteComment(tripId, commentId, user);
        return ResponseEntity.noContent().build();
    }
}
