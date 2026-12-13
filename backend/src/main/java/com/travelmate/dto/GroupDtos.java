package com.travelmate.dto;

import com.travelmate.entity.enums.InvitationStatus;
import com.travelmate.entity.enums.MemberRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class GroupDtos {
    private GroupDtos() {
    }

    public record InvitationRequest(@NotBlank @Email String email, MemberRole role, @Size(max = 500) String message) {
    }

    public record InvitationDto(Long id, Long tripId, String tripName, String destinationName, LocalDate startDate,
                                LocalDate endDate, String invitedEmail, String invitedByName, MemberRole role,
                                InvitationStatus status, String message, LocalDateTime createdAt) {
    }

    public record MemberDto(Long id, Long userId, String fullName, String email, String avatarUrl, MemberRole role,
                            LocalDateTime joinedAt) {
    }

    public record UpdateMemberRoleRequest(@NotNull MemberRole role) {
    }

    public record CommentRequest(@NotBlank @Size(max = 2000) String content, Long activityId, boolean suggestion) {
    }

    public record CommentDto(Long id, Long userId, String userName, String avatarUrl, String content,
                             Long activityId, String activityName, boolean suggestion, LocalDateTime createdAt) {
    }
}
