package com.travelmate.controller;

import com.travelmate.dto.MiscDtos.FavouriteDto;
import com.travelmate.dto.MiscDtos.FavouriteRequest;
import com.travelmate.entity.enums.FavouriteTargetType;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.FavouriteService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Favourites")
@RestController
@RequestMapping("/api/favourites")
@RequiredArgsConstructor
public class FavouriteController {
    private final FavouriteService service;

    @GetMapping
    public List<FavouriteDto> list(@AuthenticationPrincipal UserPrincipal user) {
        return service.list(user);
    }

    @PostMapping
    public FavouriteDto add(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody FavouriteRequest req) {
        return service.add(req, user);
    }

    @DeleteMapping("/{targetType}/{targetId}")
    public ResponseEntity<Void> remove(@AuthenticationPrincipal UserPrincipal user,
                                       @PathVariable FavouriteTargetType targetType, @PathVariable Long targetId) {
        service.remove(targetType, targetId, user);
        return ResponseEntity.noContent().build();
    }
}
