package com.travelmate.controller;

import com.travelmate.dto.CommonDtos.PageResponse;
import com.travelmate.dto.MiscDtos.CountDto;
import com.travelmate.dto.MiscDtos.NotificationDto;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.NotificationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "Notifications")
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService service;

    @GetMapping
    public PageResponse<NotificationDto> list(@AuthenticationPrincipal UserPrincipal user,
                                              @RequestParam(defaultValue = "false") boolean unreadOnly,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return service.list(user.getId(), unreadOnly, page, size);
    }

    @GetMapping("/unread-count")
    public CountDto unread(@AuthenticationPrincipal UserPrincipal user) {
        return new CountDto(service.unreadCount(user.getId()));
    }

    @PatchMapping("/{id}/read")
    public NotificationDto read(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                                @RequestParam(defaultValue = "true") boolean read) {
        return service.markRead(user.getId(), id, read);
    }

    @PostMapping("/read-all")
    public Map<String, Integer> readAll(@AuthenticationPrincipal UserPrincipal user) {
        return Map.of("updated", service.markAllRead(user.getId()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        service.delete(user.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
