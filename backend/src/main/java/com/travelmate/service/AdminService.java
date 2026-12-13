package com.travelmate.service;

import com.travelmate.dto.CommonDtos.NameCount;
import com.travelmate.dto.CommonDtos.PageResponse;
import com.travelmate.dto.MiscDtos.*;
import com.travelmate.dto.UserDtos.UserDto;
import com.travelmate.entity.Role;
import com.travelmate.entity.Trip;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.RoleName;
import com.travelmate.entity.enums.TripStatus;
import com.travelmate.exception.BadRequestException;
import com.travelmate.exception.NotFoundException;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.*;
import com.travelmate.repository.spec.SearchSpecs;
import com.travelmate.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminService {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final TripRepository tripRepository;
    private final BookingRecordRepository bookingRepository;
    private final StateRepository stateRepository;
    private final DestinationRepository destinationRepository;
    private final AttractionRepository attractionRepository;
    private final ActivityRepository activityRepository;
    private final HotelRepository hotelRepository;
    private final TransportOptionRepository transportRepository;
    private final ReviewRepository reviewRepository;
    private final ExpenseRepository expenseRepository;
    private final AIConversationRepository conversationRepository;

    @Transactional(readOnly = true)
    public AdminDashboardDto dashboard() {
        Map<String, Long> bookingStatuses = new LinkedHashMap<>();
        for (com.travelmate.entity.enums.BookingStatus s : com.travelmate.entity.enums.BookingStatus.values()) {
            bookingStatuses.put(s.name(), bookingRepository.countByStatus(s));
        }
        Map<Long, String> stateNames = new HashMap<>();
        stateRepository.findAll().forEach(st -> stateNames.put(st.getId(), st.getName()));
        List<NameCount> perState = destinationRepository.countPerState().stream()
                .filter(r -> r[0] != null)
                .map(r -> new NameCount(stateNames.getOrDefault((Long) r[0], "?"), (Long) r[1]))
                .sorted(Comparator.comparing(NameCount::name)).toList();
        return new AdminDashboardDto(userRepository.count(),
                userRepository.countByCreatedAtAfter(LocalDateTime.now().minusDays(30)), tripRepository.count(),
                tripRepository.countByStatus(TripStatus.PLANNING), tripRepository.countByStatus(TripStatus.UPCOMING),
                tripRepository.countByStatus(TripStatus.ONGOING), tripRepository.countByStatus(TripStatus.COMPLETED),
                tripRepository.countByStatus(TripStatus.CANCELLED), bookingRepository.count(), bookingStatuses,
                popularDestinations(), stateRepository.count(), destinationRepository.count(),
                attractionRepository.count(), activityRepository.count(), hotelRepository.count(),
                transportRepository.count(), reviewRepository.count(), conversationRepository.count(), perState);
    }

    private List<NameCount> popularDestinations() {
        return tripRepository.countByDestination().stream().limit(8)
                .map(r -> new NameCount((String) r[0], (Long) r[1])).toList();
    }

    @Transactional(readOnly = true)
    public AnalyticsDto analytics() {
        LocalDateTime from = YearMonth.now().minusMonths(11).atDay(1).atStartOfDay();
        List<MonthCount> trips = perMonth(tripRepository.findAll().stream().map(Trip::getCreatedAt)
                .filter(d -> d != null && !d.isBefore(from)).toList());
        List<MonthCount> signups = perMonth(userRepository.findAll().stream().map(User::getCreatedAt)
                .filter(d -> d != null && !d.isBefore(from)).toList());
        List<NameCount> tripsByStatus = Arrays.stream(TripStatus.values())
                .map(s -> new NameCount(s.name(), tripRepository.countByStatus(s))).toList();
        List<NameCount> catList = group(activityRepository.findAll().stream().map(a -> a.getCategory().name()));
        List<NameCount> typeList = group(bookingRepository.findAll().stream().map(b -> b.getBookingType().name()));
        List<NameCount> expenseCats = group(expenseRepository.findAll().stream().map(e -> e.getCategory().name()));
        return new AnalyticsDto(trips, signups, tripsByStatus, popularDestinations(), catList, typeList, expenseCats);
    }

    private static List<NameCount> group(java.util.stream.Stream<String> values) {
        Map<String, Long> m = values.collect(Collectors.groupingBy(v -> v, TreeMap::new, Collectors.counting()));
        return m.entrySet().stream().map(e -> new NameCount(e.getKey(), e.getValue())).toList();
    }

    private static List<MonthCount> perMonth(List<LocalDateTime> dates) {
        Map<YearMonth, Long> counts = new TreeMap<>();
        YearMonth now = YearMonth.now();
        for (int i = 11; i >= 0; i--) {
            counts.put(now.minusMonths(i), 0L);
        }
        for (LocalDateTime d : dates) {
            YearMonth ym = YearMonth.from(d);
            if (counts.containsKey(ym)) {
                counts.merge(ym, 1L, Long::sum);
            }
        }
        return counts.entrySet().stream().map(e -> new MonthCount(e.getKey().toString(), e.getValue())).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<UserDto> users(String q, int page, int size) {
        return PageResponse.of(userRepository.findAll(SearchSpecs.users(DestinationService.blankToNull(q)),
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("id"))), DtoMapper::toUserDto);
    }

    @Transactional
    public UserDto updateRoles(Long userId, List<RoleName> roles, UserPrincipal admin) {
        User u = userRepository.findById(userId).orElseThrow(() -> NotFoundException.of("User", userId));
        if (u.getId().equals(admin.getId()) && !roles.contains(RoleName.ROLE_ADMIN)) {
            throw new BadRequestException("You cannot remove your own admin role");
        }
        Set<Role> newRoles = new HashSet<>();
        for (RoleName rn : new HashSet<>(roles)) {
            newRoles.add(roleRepository.findByName(rn).orElseGet(() -> roleRepository.save(new Role(rn))));
        }
        if (newRoles.stream().noneMatch(r -> r.getName() == RoleName.ROLE_TRAVELER)) {
            newRoles.add(roleRepository.findByName(RoleName.ROLE_TRAVELER).orElseThrow());
        }
        u.getRoles().clear();
        u.getRoles().addAll(newRoles);
        return DtoMapper.toUserDto(u);
    }

    @Transactional
    public UserDto setEnabled(Long userId, boolean enabled, UserPrincipal admin) {
        User u = userRepository.findById(userId).orElseThrow(() -> NotFoundException.of("User", userId));
        if (u.getId().equals(admin.getId()) && !enabled) {
            throw new BadRequestException("You cannot disable your own account");
        }
        u.setEnabled(enabled);
        return DtoMapper.toUserDto(u);
    }
}
