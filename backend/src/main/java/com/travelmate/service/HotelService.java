package com.travelmate.service;

import com.travelmate.dto.CommonDtos.PageResponse;
import com.travelmate.dto.HotelDtos.HotelDto;
import com.travelmate.dto.HotelDtos.HotelRequest;
import com.travelmate.entity.Hotel;
import com.travelmate.entity.User;
import com.travelmate.entity.enums.PriceTier;
import com.travelmate.entity.enums.PropertyType;
import com.travelmate.exception.BadRequestException;
import com.travelmate.exception.ForbiddenException;
import com.travelmate.exception.NotFoundException;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.DestinationRepository;
import com.travelmate.repository.HotelRepository;
import com.travelmate.repository.UserRepository;
import com.travelmate.repository.spec.SearchSpecs;
import com.travelmate.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Accommodation listings for planning. No inventory, no reservations, no live prices.
 * Travellers may add a stay they found elsewhere (user-contributed) so it can be saved to a trip.
 */
@Service
@RequiredArgsConstructor
public class HotelService {
    private final HotelRepository hotelRepository;
    private final DestinationRepository destinationRepository;
    private final UserRepository userRepository;
    private final DestinationService destinationService;

    @Transactional(readOnly = true)
    public PageResponse<HotelDto> search(String q, Long destinationId, String state, PropertyType type, PriceTier tier,
                                         int page, int size) {
        Long stateId = DestinationService.blankToNull(state) == null ? null : destinationService.resolveState(state).getId();
        PageRequest pr = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 60), Sort.by("name").and(Sort.by("id")));
        return PageResponse.of(hotelRepository.findAll(SearchSpecs.hotels(DestinationService.blankToNull(q),
                destinationId, stateId, type, tier), pr), DtoMapper::toHotelDto);
    }

    public Hotel find(Long id) {
        return hotelRepository.findById(id).orElseThrow(() -> NotFoundException.of("Hotel", id));
    }

    @Transactional(readOnly = true)
    public HotelDto get(Long id) {
        return DtoMapper.toHotelDto(find(id));
    }

    @Transactional(readOnly = true)
    public List<HotelDto> forDestination(Long destinationId) {
        return hotelRepository.findByDestinationIdAndActiveTrueOrderByNameAsc(destinationId).stream()
                .map(DtoMapper::toHotelDto).toList();
    }

    /** Admin creates curated listings; travellers create user-contributed ones. */
    @Transactional
    public HotelDto create(HotelRequest req, UserPrincipal principal, boolean admin) {
        Hotel h = new Hotel();
        apply(h, req);
        h.setUserContributed(!admin);
        h.setSourceName(admin ? "Added by a TravelMate admin" : "Added by a TravelMate traveller");
        User u = userRepository.findById(principal.getId()).orElseThrow(() -> NotFoundException.of("User", principal.getId()));
        h.setCreatedBy(u);
        if (h.getDescription() == null || h.getDescription().isBlank()) {
            h.setDescription(admin ? null : "Added by a traveller for planning. Details have not been verified by TravelMate.");
        }
        return DtoMapper.toHotelDto(hotelRepository.save(h));
    }

    @Transactional
    public HotelDto update(Long id, HotelRequest req, UserPrincipal principal, boolean admin) {
        Hotel h = find(id);
        requireEditable(h, principal, admin);
        apply(h, req);
        return DtoMapper.toHotelDto(h);
    }

    @Transactional
    public void delete(Long id, UserPrincipal principal, boolean admin) {
        Hotel h = find(id);
        requireEditable(h, principal, admin);
        // Soft delete keeps booking records that reference the stay intact.
        h.setActive(false);
    }

    private static void requireEditable(Hotel h, UserPrincipal principal, boolean admin) {
        if (admin) {
            return;
        }
        if (!h.isUserContributed() || h.getCreatedBy() == null || !h.getCreatedBy().getId().equals(principal.getId())) {
            throw new ForbiddenException("You can only edit stays you added yourself");
        }
    }

    private void apply(Hotel h, HotelRequest r) {
        if (r.estPriceMin() != null && r.estPriceMax() != null && r.estPriceMin().compareTo(r.estPriceMax()) > 0) {
            throw new BadRequestException("INVALID_RANGE", "Minimum price cannot be greater than maximum price");
        }
        if (r.website() != null && !r.website().isBlank() && !r.website().matches("^https?://.+")) {
            throw new BadRequestException("INVALID_URL", "Website must start with http:// or https://");
        }
        h.setDestination(destinationRepository.findById(r.destinationId())
                .orElseThrow(() -> NotFoundException.of("Destination", r.destinationId())));
        h.setName(r.name().trim());
        h.setPropertyType(r.propertyType());
        h.setPriceTier(r.priceTier());
        h.setArea(r.area());
        h.setAddress(r.address());
        h.setDescription(r.description());
        h.setLatitude(r.latitude());
        h.setLongitude(r.longitude());
        h.setAmenities(r.amenities() == null ? new ArrayList<>() : new ArrayList<>(r.amenities()));
        h.setWebsite(DestinationService.blankToNull(r.website()));
        h.setEstPriceMin(r.estPriceMin());
        h.setEstPriceMax(r.estPriceMax());
    }
}
