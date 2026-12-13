package com.travelmate.service.impl;

import com.travelmate.dto.AuthDtos.AuthResponse;
import com.travelmate.dto.AuthDtos.LoginRequest;
import com.travelmate.dto.AuthDtos.RegisterRequest;
import com.travelmate.entity.RevokedToken;
import com.travelmate.entity.Role;
import com.travelmate.entity.User;
import com.travelmate.entity.UserPreference;
import com.travelmate.entity.enums.RoleName;
import com.travelmate.entity.enums.TravelStyle;
import com.travelmate.exception.ConflictException;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.RevokedTokenRepository;
import com.travelmate.repository.RoleRepository;
import com.travelmate.repository.TripInvitationRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.security.JwtService;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.AuthService;
import com.travelmate.service.CurrencyService;
import com.travelmate.entity.enums.InvitationStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final TripInvitationRepository invitationRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final CurrencyService currencyService;

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("EMAIL_TAKEN", "An account with this email already exists");
        }
        String currency = req.preferredCurrency() == null ? "INR" : req.preferredCurrency();
        currencyService.validateSupported(currency);

        User user = new User();
        user.setFullName(req.fullName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        Role traveler = roleRepository.findByName(RoleName.ROLE_TRAVELER)
                .orElseGet(() -> roleRepository.save(new Role(RoleName.ROLE_TRAVELER)));
        user.getRoles().add(traveler);

        UserPreference pref = new UserPreference();
        pref.setUser(user);
        pref.setPreferredCurrency(currency);
        pref.setTravelStyle(req.travelStyle() == null ? TravelStyle.BALANCED : req.travelStyle());
        pref.setInterests(req.interests() == null ? new ArrayList<>() : new ArrayList<>(req.interests()));
        user.setPreference(pref);
        userRepository.save(user);

        // Link any pending invitations sent to this email before the account existed
        invitationRepository.findForEmail(email, InvitationStatus.PENDING).forEach(i -> i.setInvitedUser(user));

        UserPrincipal principal = UserPrincipal.from(user);
        return new AuthResponse(jwtService.generateToken(principal), "Bearer", jwtService.getExpirationSeconds(),
                DtoMapper.toUserDto(user));
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.email().trim().toLowerCase(Locale.ROOT), req.password()));
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();
        User user = userRepository.findById(principal.getId()).orElseThrow();
        return new AuthResponse(jwtService.generateToken(principal), "Bearer", jwtService.getExpirationSeconds(),
                DtoMapper.toUserDto(user));
    }

    @Override
    @Transactional
    public void logout(String bearerToken) {
        if (bearerToken == null || !bearerToken.startsWith("Bearer ")) {
            return;
        }
        jwtService.parse(bearerToken.substring(7)).ifPresent(claims -> {
            if (!revokedTokenRepository.existsByJti(claims.getId())) {
                LocalDateTime exp = LocalDateTime.ofInstant(claims.getExpiration().toInstant(), ZoneOffset.UTC);
                revokedTokenRepository.save(new RevokedToken(claims.getId(), exp));
            }
        });
    }
}
