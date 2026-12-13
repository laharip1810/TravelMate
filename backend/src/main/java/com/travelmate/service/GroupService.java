package com.travelmate.service;

import com.travelmate.dto.GroupDtos.*;
import com.travelmate.entity.*;
import com.travelmate.entity.enums.InvitationStatus;
import com.travelmate.entity.enums.MemberRole;
import com.travelmate.entity.enums.NotificationType;
import com.travelmate.exception.BadRequestException;
import com.travelmate.exception.ConflictException;
import com.travelmate.exception.ForbiddenException;
import com.travelmate.exception.NotFoundException;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.*;
import com.travelmate.security.UserPrincipal;
import com.travelmate.util.ReferenceGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class GroupService {
    private final TripMemberRepository memberRepository;
    private final TripInvitationRepository invitationRepository;
    private final TripCommentRepository commentRepository;
    private final ActivityRepository activityRepository;
    private final UserRepository userRepository;
    private final TripAccessService access;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public List<MemberDto> members(Long tripId, UserPrincipal user) {
        access.requireView(tripId, user);
        return memberRepository.findByTripIdWithUser(tripId).stream().map(DtoMapper::toMemberDto).toList();
    }

    @Transactional
    public MemberDto updateRole(Long tripId, Long memberId, MemberRole role, UserPrincipal user) {
        access.requireOwner(tripId, user);
        TripMember m = memberRepository.findById(memberId).filter(x -> x.getTrip().getId().equals(tripId))
                .orElseThrow(() -> NotFoundException.of("Member", memberId));
        if (m.getRole() == MemberRole.OWNER || role == MemberRole.OWNER) {
            throw new BadRequestException("Ownership cannot be changed here");
        }
        m.setRole(role);
        return DtoMapper.toMemberDto(m);
    }

    @Transactional
    public void removeMember(Long tripId, Long memberId, UserPrincipal user) {
        TripMember m = memberRepository.findById(memberId).filter(x -> x.getTrip().getId().equals(tripId))
                .orElseThrow(() -> NotFoundException.of("Member", memberId));
        boolean self = m.getUser().getId().equals(user.getId());
        if (!self) {
            access.requireOwner(tripId, user);
        } else {
            access.requireView(tripId, user);
        }
        if (m.getRole() == MemberRole.OWNER) {
            throw new BadRequestException("The owner cannot leave or be removed. Delete the trip instead.");
        }
        memberRepository.delete(m);
    }

    @Transactional(readOnly = true)
    public List<InvitationDto> invitations(Long tripId, UserPrincipal user) {
        access.requireView(tripId, user);
        return invitationRepository.findByTripIdOrderByCreatedAtDesc(tripId).stream().map(DtoMapper::toInvitationDto).toList();
    }

    @Transactional
    public InvitationDto invite(Long tripId, InvitationRequest req, UserPrincipal user) {
        Trip trip = access.requireOwner(tripId, user);
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        MemberRole role = req.role() == null ? MemberRole.MEMBER : req.role();
        if (role == MemberRole.OWNER) {
            throw new BadRequestException("Invite people as MEMBER or VIEWER");
        }
        if (email.equalsIgnoreCase(user.getEmail())) {
            throw new BadRequestException("You are already part of this trip");
        }
        User invitee = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (invitee != null && access.isMember(tripId, invitee.getId())) {
            throw new ConflictException("ALREADY_MEMBER", "This person is already a member of the trip");
        }
        if (invitationRepository.existsByTripIdAndInvitedEmailIgnoreCaseAndStatus(tripId, email, InvitationStatus.PENDING)) {
            throw new ConflictException("ALREADY_INVITED", "An invitation is already pending for this email");
        }
        TripInvitation inv = new TripInvitation();
        inv.setTrip(trip);
        inv.setInvitedBy(userRepository.getReferenceById(user.getId()));
        inv.setInvitedEmail(email);
        inv.setInvitedUser(invitee);
        inv.setRole(role);
        inv.setToken(ReferenceGenerator.token());
        inv.setMessage(req.message());
        invitationRepository.save(inv);
        if (invitee != null) {
            notificationService.notify(invitee, NotificationType.INVITATION, "Trip invitation",
                    user.getFullName() + " invited you to join \"" + trip.getName() + "\" (" + trip.getDestinationName()
                            + ") as " + role.name().toLowerCase(Locale.ROOT) + ".", "/app/group", "INVITATION", inv.getId());
        }
        return DtoMapper.toInvitationDto(inv);
    }

    @Transactional
    public void cancelInvitation(Long tripId, Long invitationId, UserPrincipal user) {
        access.requireOwner(tripId, user);
        TripInvitation inv = invitationRepository.findById(invitationId).filter(i -> i.getTrip().getId().equals(tripId))
                .orElseThrow(() -> NotFoundException.of("Invitation", invitationId));
        if (inv.getStatus() == InvitationStatus.PENDING) {
            inv.setStatus(InvitationStatus.CANCELLED);
            inv.setRespondedAt(LocalDateTime.now());
        }
    }

    @Transactional(readOnly = true)
    public List<InvitationDto> myInvitations(UserPrincipal user) {
        return invitationRepository.findForEmail(user.getEmail(), InvitationStatus.PENDING).stream()
                .map(DtoMapper::toInvitationDto).toList();
    }

    @Transactional
    public InvitationDto respond(Long invitationId, boolean accept, UserPrincipal user) {
        TripInvitation inv = invitationRepository.findById(invitationId)
                .orElseThrow(() -> NotFoundException.of("Invitation", invitationId));
        if (!inv.getInvitedEmail().equalsIgnoreCase(user.getEmail())) {
            throw new ForbiddenException("This invitation was sent to a different email address");
        }
        if (inv.getStatus() != InvitationStatus.PENDING) {
            throw new ConflictException("INVITATION_CLOSED", "This invitation is no longer pending");
        }
        inv.setStatus(accept ? InvitationStatus.ACCEPTED : InvitationStatus.REJECTED);
        inv.setRespondedAt(LocalDateTime.now());
        User me = userRepository.getReferenceById(user.getId());
        inv.setInvitedUser(me);
        if (accept && !access.isMember(inv.getTrip().getId(), user.getId())) {
            memberRepository.save(new TripMember(inv.getTrip(), me, inv.getRole()));
        }
        notificationService.notify(inv.getInvitedBy(), NotificationType.INVITATION,
                accept ? "Invitation accepted" : "Invitation declined",
                user.getFullName() + (accept ? " joined " : " declined your invitation to ") + "\"" + inv.getTrip().getName() + "\".",
                "/app/trips/" + inv.getTrip().getId() + "/group", "TRIP", inv.getTrip().getId());
        return DtoMapper.toInvitationDto(inv);
    }

    @Transactional(readOnly = true)
    public List<CommentDto> comments(Long tripId, UserPrincipal user) {
        access.requireView(tripId, user);
        return commentRepository.findByTripId(tripId).stream().map(DtoMapper::toCommentDto).toList();
    }

    /** Any member (including viewers) can comment and suggest activities. */
    @Transactional
    public CommentDto addComment(Long tripId, CommentRequest req, UserPrincipal user) {
        Trip trip = access.requireView(tripId, user);
        if (!access.isMember(tripId, user.getId())) {
            throw new ForbiddenException("Only trip members can comment");
        }
        TripComment c = new TripComment();
        c.setTrip(trip);
        c.setUser(userRepository.getReferenceById(user.getId()));
        c.setContent(req.content().trim());
        c.setSuggestion(req.suggestion() || req.activityId() != null);
        if (req.activityId() != null) {
            c.setActivity(activityRepository.findById(req.activityId())
                    .orElseThrow(() -> NotFoundException.of("Activity", req.activityId())));
        }
        commentRepository.save(c);
        if (c.isSuggestion()) {
            for (TripMember m : memberRepository.findByTripIdWithUser(tripId)) {
                if (!m.getUser().getId().equals(user.getId())) {
                    notificationService.notify(m.getUser(), NotificationType.ACTIVITY_SUGGESTION, "New activity suggestion",
                            user.getFullName() + " suggested " + (c.getActivity() != null ? "\"" + c.getActivity().getName() + "\"" : "an idea")
                                    + " for \"" + trip.getName() + "\".", "/app/trips/" + tripId, "TRIP", tripId);
                }
            }
        }
        return DtoMapper.toCommentDto(c);
    }

    @Transactional
    public void deleteComment(Long tripId, Long commentId, UserPrincipal user) {
        TripComment c = commentRepository.findById(commentId).filter(x -> x.getTrip().getId().equals(tripId))
                .orElseThrow(() -> NotFoundException.of("Comment", commentId));
        boolean owner = access.roleOf(tripId, user.getId()).map(r -> r == MemberRole.OWNER).orElse(false);
        if (!owner && !c.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("You can only delete your own comments");
        }
        commentRepository.delete(c);
    }
}
