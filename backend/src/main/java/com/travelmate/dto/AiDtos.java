package com.travelmate.dto;

import com.travelmate.entity.enums.AiSource;
import com.travelmate.entity.enums.MessageRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class AiDtos {
    private AiDtos() {
    }

    public record ChatRequest(@NotBlank @Size(max = 2000) String message, Long conversationId, Long tripId) {
    }

    public record AiMessageDto(Long id, MessageRole role, String content, AiSource source, LocalDateTime createdAt) {
    }

    public record ChatResponse(Long conversationId, AiMessageDto userMessage, AiMessageDto reply,
                               boolean aiConfigured, String notice) {
    }

    public record ConversationDto(Long id, String title, Long tripId, String tripName, LocalDateTime createdAt,
                                  LocalDateTime updatedAt, List<AiMessageDto> messages) {
    }

    public record SuggestionsDto(List<String> questions, boolean aiConfigured, String notice) {
    }
}
