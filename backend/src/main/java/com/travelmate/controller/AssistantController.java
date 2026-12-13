package com.travelmate.controller;

import com.travelmate.dto.AiDtos.*;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.AiAssistantService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "TravelMate AI")
@RestController
@RequestMapping("/api/assistant")
@RequiredArgsConstructor
public class AssistantController {
    private final AiAssistantService service;

    @PostMapping("/chat")
    public ChatResponse chat(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody ChatRequest req) {
        return service.chat(req, user);
    }

    @GetMapping("/conversations")
    public List<ConversationDto> conversations(@AuthenticationPrincipal UserPrincipal user) {
        return service.conversations(user);
    }

    @GetMapping("/conversations/{id}")
    public ConversationDto conversation(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        return service.conversation(id, user);
    }

    @DeleteMapping("/conversations/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        service.deleteConversation(id, user);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/suggestions")
    public SuggestionsDto suggestions(@AuthenticationPrincipal UserPrincipal user,
                                      @RequestParam(required = false) Long tripId) {
        return service.suggestions(tripId, user);
    }
}
