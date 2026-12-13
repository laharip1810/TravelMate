package com.travelmate.controller;

import com.travelmate.dto.CommonDtos.MessageResponse;
import com.travelmate.dto.UserDtos.*;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "Users")
@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;

    @GetMapping
    public UserDto me(@AuthenticationPrincipal UserPrincipal user) {
        return userService.me(user.getId());
    }

    @PutMapping
    public UserDto update(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody UpdateProfileRequest req) {
        return userService.updateProfile(user.getId(), req);
    }

    @PutMapping("/password")
    public MessageResponse changePassword(@AuthenticationPrincipal UserPrincipal user,
                                          @Valid @RequestBody ChangePasswordRequest req) {
        userService.changePassword(user.getId(), req);
        return new MessageResponse("Password updated");
    }

    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UserDto avatar(@AuthenticationPrincipal UserPrincipal user, @RequestParam("file") MultipartFile file) {
        return userService.uploadAvatar(user.getId(), file);
    }

    @DeleteMapping("/avatar")
    public UserDto removeAvatar(@AuthenticationPrincipal UserPrincipal user) {
        return userService.removeAvatar(user.getId());
    }

    @GetMapping("/history")
    public TravelHistoryDto history(@AuthenticationPrincipal UserPrincipal user) {
        return userService.history(user.getId());
    }
}
