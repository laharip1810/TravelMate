package com.travelmate.controller;

import com.travelmate.dto.MiscDtos.*;
import com.travelmate.entity.enums.ReviewTargetType;
import com.travelmate.security.SecurityUtils;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.ReviewService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Reviews")
@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
public class ReviewController {
    private final ReviewService service;

    @GetMapping
    public ReviewListResponse list(@RequestParam ReviewTargetType targetType, @RequestParam Long targetId) {
        return service.forTarget(targetType, targetId);
    }

    @GetMapping("/mine")
    public List<ReviewDto> mine() {
        return service.mine(SecurityUtils.requirePrincipal());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewDto create(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody ReviewRequest req) {
        return service.create(req, user);
    }

    @PutMapping("/{id}")
    public ReviewDto update(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id,
                            @Valid @RequestBody ReviewUpdateRequest req) {
        return service.update(id, req, user);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserPrincipal user, @PathVariable Long id) {
        service.delete(id, user);
        return ResponseEntity.noContent().build();
    }
}
