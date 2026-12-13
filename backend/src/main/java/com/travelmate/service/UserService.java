package com.travelmate.service;

import com.travelmate.dto.TripDtos.TripDto;
import com.travelmate.dto.UserDtos.*;
import com.travelmate.entity.Trip;
import com.travelmate.entity.User;
import com.travelmate.entity.UserPreference;
import com.travelmate.entity.enums.TripStatus;
import com.travelmate.exception.BadRequestException;
import com.travelmate.exception.NotFoundException;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.TripRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.repository.UserAvatarRepository;
import com.travelmate.entity.UserAvatar;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class UserService {
    private static final Map<String, String> ALLOWED_IMAGE_TYPES = Map.of(
            "image/jpeg", ".jpg", "image/png", ".png", "image/webp", ".webp", "image/gif", ".gif");

    private final UserRepository userRepository;
    private final UserAvatarRepository avatarRepository;
    private final TripRepository tripRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrencyService currencyService;
    private final TripService tripService;

    public User getUser(Long id) {
        return userRepository.findById(id).orElseThrow(() -> NotFoundException.of("User", id));
    }

    @Transactional(readOnly = true)
    public UserDto me(Long userId) {
        return DtoMapper.toUserDto(getUser(userId));
    }

    @Transactional
    public UserDto updateProfile(Long userId, UpdateProfileRequest req) {
        User u = getUser(userId);
        u.setFullName(req.fullName().trim());
        u.setPhone(req.phone());
        u.setBio(req.bio());
        UserPreference p = u.getPreference();
        if (p == null) {
            p = new UserPreference();
            p.setUser(u);
            u.setPreference(p);
        }
        if (req.preferredCurrency() != null) {
            currencyService.validateSupported(req.preferredCurrency());
            p.setPreferredCurrency(req.preferredCurrency());
        }
        if (req.travelStyle() != null) {
            p.setTravelStyle(req.travelStyle());
        }
        if (req.interests() != null) {
            p.setInterests(new ArrayList<>(req.interests()));
        }
        p.setHomeCity(req.homeCity());
        u.setHomeState(DestinationService.blankToNull(req.homeState()));
        if (req.notificationsEnabled() != null) {
            p.setNotificationsEnabled(req.notificationsEnabled());
        }
        return DtoMapper.toUserDto(u);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest req) {
        User u = getUser(userId);
        if (!passwordEncoder.matches(req.currentPassword(), u.getPasswordHash())) {
            throw new BadRequestException("INVALID_PASSWORD", "Current password is incorrect");
        }
        u.setPasswordHash(passwordEncoder.encode(req.newPassword()));
    }

    public static final long MAX_AVATAR_BYTES = 2 * 1024 * 1024;

    /** Stores the avatar in the database (Render's filesystem is ephemeral). */
    @Transactional
    public UserDto uploadAvatar(Long userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("EMPTY_FILE", "Please choose an image to upload");
        }
        if (file.getSize() > MAX_AVATAR_BYTES) {
            throw new BadRequestException("FILE_TOO_LARGE", "Profile photos must be 2 MB or smaller");
        }
        String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        if (!ALLOWED_IMAGE_TYPES.containsKey(type)) {
            throw new BadRequestException("UNSUPPORTED_TYPE", "Only JPEG, PNG, WebP or GIF images are allowed");
        }
        try {
            byte[] bytes = file.getBytes();
            if (!looksLikeImage(bytes)) {
                throw new BadRequestException("UNSUPPORTED_TYPE", "The file does not look like a valid image");
            }
            User u = getUser(userId);
            java.time.LocalDateTime now = java.time.LocalDateTime.now();
            UserAvatar avatar = avatarRepository.findById(userId).orElseGet(UserAvatar::new);
            avatar.setUserId(userId);
            avatar.setData(bytes);
            avatar.setContentType(type);
            avatar.setUpdatedAt(now);
            avatarRepository.save(avatar);
            u.setAvatarUpdatedAt(now);
            return DtoMapper.toUserDto(u);
        } catch (IOException e) {
            throw new BadRequestException("Could not read the uploaded image");
        }
    }

    @Transactional
    public UserDto removeAvatar(Long userId) {
        User u = getUser(userId);
        avatarRepository.findById(userId).ifPresent(avatarRepository::delete);
        u.setAvatarUpdatedAt(null);
        return DtoMapper.toUserDto(u);
    }

    public record Avatar(byte[] data, String contentType) {
    }

    @Transactional(readOnly = true)
    public java.util.Optional<Avatar> avatar(Long userId) {
        return avatarRepository.findById(userId).map(a -> new Avatar(a.getData(), a.getContentType()));
    }

    static boolean looksLikeImage(byte[] h) {
        if (h.length < 4) {
            return false;
        }
        boolean jpeg = (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8;
        boolean png = (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G';
        boolean gif = h[0] == 'G' && h[1] == 'I' && h[2] == 'F';
        boolean webp = h.length >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P';
        return jpeg || png || gif || webp;
    }

    @Transactional(readOnly = true)
    public TravelHistoryDto history(Long userId) {
        List<Trip> trips = tripRepository.findAccessibleByUser(userId, true).stream()
                .filter(t -> t.getStatus() == TripStatus.COMPLETED).toList();
        List<TripDto> dtos = trips.stream().map(t -> tripService.toDto(t, userId)).toList();
        long countries = trips.stream().filter(t -> t.getDestination() != null && t.getDestination().getState() != null)
                .map(t -> t.getDestination().getState().getId()).distinct().count();
        long destinations = trips.stream().map(Trip::getDestinationName).distinct().count();
        return new TravelHistoryDto(trips.size(), (int) countries, (int) destinations, dtos);
    }
}
