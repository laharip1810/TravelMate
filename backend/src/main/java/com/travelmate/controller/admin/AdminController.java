package com.travelmate.controller.admin;

import com.travelmate.dto.CommonDtos.PageResponse;
import com.travelmate.dto.MiscDtos.*;
import com.travelmate.dto.UserDtos.UserDto;
import com.travelmate.entity.enums.ReviewStatus;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.AdminService;
import com.travelmate.service.CurrencyService;
import com.travelmate.service.ReviewService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Admin")
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService adminService;
    private final CurrencyService currencyService;
    private final ReviewService reviewService;

    @GetMapping("/dashboard")
    public AdminDashboardDto dashboard() {
        return adminService.dashboard();
    }

    @GetMapping("/analytics")
    public AnalyticsDto analytics() {
        return adminService.analytics();
    }

    @GetMapping("/users")
    public PageResponse<UserDto> users(@RequestParam(required = false) String q,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return adminService.users(q, page, size);
    }

    @PatchMapping("/users/{id}/roles")
    public UserDto roles(@AuthenticationPrincipal UserPrincipal admin, @PathVariable Long id,
                         @Valid @RequestBody RoleUpdateRequest req) {
        return adminService.updateRoles(id, req.roles(), admin);
    }

    @PatchMapping("/users/{id}/status")
    public UserDto status(@AuthenticationPrincipal UserPrincipal admin, @PathVariable Long id,
                          @Valid @RequestBody UserStatusRequest req) {
        return adminService.setEnabled(id, req.enabled(), admin);
    }

    @GetMapping("/rates")
    public List<RateRowDto> rates() {
        return currencyService.rateTable();
    }

    @PutMapping("/rates")
    public RateRowDto updateRate(@Valid @RequestBody RateUpdateRequest req) {
        return currencyService.updateRate(req.currency(), req.perUsd());
    }

    @GetMapping("/reviews")
    public PageResponse<ReviewDto> reviews(@RequestParam(required = false) ReviewStatus status,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return reviewService.adminList(status, page, size);
    }

    @PatchMapping("/reviews/{id}")
    public ReviewDto moderate(@PathVariable Long id, @Valid @RequestBody ReviewModerationRequest req) {
        return reviewService.moderate(id, req.status());
    }

    @DeleteMapping("/reviews/{id}")
    public ResponseEntity<Void> deleteReview(@AuthenticationPrincipal UserPrincipal admin, @PathVariable Long id) {
        reviewService.delete(id, admin);
        return ResponseEntity.noContent().build();
    }
}
