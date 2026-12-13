package com.travelmate.service;

import com.travelmate.dto.AiDtos.*;
import com.travelmate.security.UserPrincipal;

import java.util.List;

public interface AiAssistantService {
    ChatResponse chat(ChatRequest request, UserPrincipal user);

    List<ConversationDto> conversations(UserPrincipal user);

    ConversationDto conversation(Long id, UserPrincipal user);

    void deleteConversation(Long id, UserPrincipal user);

    SuggestionsDto suggestions(Long tripId, UserPrincipal user);
}
