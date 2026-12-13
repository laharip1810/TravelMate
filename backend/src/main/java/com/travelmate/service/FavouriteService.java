package com.travelmate.service;

import com.travelmate.dto.MiscDtos.FavouriteDto;
import com.travelmate.dto.MiscDtos.FavouriteRequest;
import com.travelmate.entity.Favourite;
import com.travelmate.entity.enums.FavouriteTargetType;
import com.travelmate.exception.NotFoundException;
import com.travelmate.repository.*;
import com.travelmate.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class FavouriteService {
    private final FavouriteRepository favouriteRepository;
    private final UserRepository userRepository;
    private final DestinationRepository destinationRepository;
    private final HotelRepository hotelRepository;
    private final ActivityRepository activityRepository;
    private final AttractionRepository attractionRepository;

    @Transactional(readOnly = true)
    public List<FavouriteDto> list(UserPrincipal user) {
        return favouriteRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(this::toDto).filter(Objects::nonNull).toList();
    }

    @Transactional
    public FavouriteDto add(FavouriteRequest req, UserPrincipal user) {
        return favouriteRepository.findByUserIdAndTargetTypeAndTargetId(user.getId(), req.targetType(), req.targetId())
                .map(this::toDto)
                .orElseGet(() -> {
                    Favourite f = new Favourite();
                    f.setUser(userRepository.getReferenceById(user.getId()));
                    f.setTargetType(req.targetType());
                    f.setTargetId(req.targetId());
                    FavouriteDto preview = toDto(f);
                    if (preview == null) {
                        throw new NotFoundException(req.targetType() + " not found: " + req.targetId());
                    }
                    favouriteRepository.save(f);
                    return toDto(f);
                });
    }

    @Transactional
    public void remove(FavouriteTargetType type, Long targetId, UserPrincipal user) {
        favouriteRepository.findByUserIdAndTargetTypeAndTargetId(user.getId(), type, targetId)
                .ifPresent(favouriteRepository::delete);
    }

    private FavouriteDto toDto(Favourite f) {
        return switch (f.getTargetType()) {
            case DESTINATION -> destinationRepository.findWithStateById(f.getTargetId()).map(d -> new FavouriteDto(f.getId(),
                    f.getTargetType(), d.getId(), d.getName(), d.getMainImageUrl(), d.getWikipediaTitle(),
                    d.getCategory() + " · " + d.getStateName(), "/destinations/" + d.getSlug(), f.getCreatedAt())).orElse(null);
            case HOTEL -> hotelRepository.findById(f.getTargetId()).map(h -> new FavouriteDto(f.getId(),
                    f.getTargetType(), h.getId(), h.getName(), null, h.getDestination().getWikipediaTitle(),
                    h.getDestination().getName(), "/app/stays/" + h.getId(), f.getCreatedAt())).orElse(null);
            case ACTIVITY -> activityRepository.findById(f.getTargetId()).map(a -> new FavouriteDto(f.getId(),
                    f.getTargetType(), a.getId(), a.getName(), null, a.getDestination().getWikipediaTitle(),
                    a.getDestination().getName(), "/destinations/" + a.getDestination().getSlug(), f.getCreatedAt())).orElse(null);
            case ATTRACTION -> attractionRepository.findById(f.getTargetId()).map(a -> new FavouriteDto(f.getId(),
                    f.getTargetType(), a.getId(), a.getName(), null, a.getDestination().getWikipediaTitle(),
                    a.getDestination().getName(), "/destinations/" + a.getDestination().getSlug(), f.getCreatedAt())).orElse(null);
        };
    }
}
