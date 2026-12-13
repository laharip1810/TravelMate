package com.travelmate.service;

import com.travelmate.dto.CommonDtos.PageResponse;
import com.travelmate.dto.MiscDtos.*;
import com.travelmate.entity.Review;
import com.travelmate.entity.enums.ReviewStatus;
import com.travelmate.entity.enums.ReviewTargetType;
import com.travelmate.exception.ConflictException;
import com.travelmate.exception.ForbiddenException;
import com.travelmate.exception.NotFoundException;
import com.travelmate.repository.*;
import com.travelmate.repository.spec.SearchSpecs;
import com.travelmate.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReviewService {
    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final DestinationRepository destinationRepository;
    private final HotelRepository hotelRepository;
    private final ActivityRepository activityRepository;

    @Transactional(readOnly = true)
    public ReviewListResponse forTarget(ReviewTargetType type, Long targetId) {
        List<ReviewDto> reviews = reviewRepository
                .findByTargetTypeAndTargetIdAndStatusOrderByCreatedAtDesc(type, targetId, ReviewStatus.VISIBLE)
                .stream().map(this::toDto).toList();
        Object[] agg = aggregate(type, targetId);
        return new ReviewListResponse(reviews, (BigDecimal) agg[0], (Long) agg[1]);
    }

    @Transactional(readOnly = true)
    public List<ReviewDto> mine(UserPrincipal user) {
        return reviewRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream().map(this::toDto).toList();
    }

    @Transactional
    public ReviewDto create(ReviewRequest req, UserPrincipal user) {
        targetName(req.targetType(), req.targetId()); // validates target exists
        if (reviewRepository.findByUserIdAndTargetTypeAndTargetId(user.getId(), req.targetType(), req.targetId()).isPresent()) {
            throw new ConflictException("ALREADY_REVIEWED", "You have already reviewed this. Edit your existing review instead.");
        }
        Review r = new Review();
        r.setUser(userRepository.getReferenceById(user.getId()));
        r.setTargetType(req.targetType());
        r.setTargetId(req.targetId());
        r.setRating(req.rating());
        r.setTitle(req.title());
        r.setBody(req.body());
        reviewRepository.saveAndFlush(r);
        recalculate(req.targetType(), req.targetId());
        return toDto(r);
    }

    @Transactional
    public ReviewDto update(Long id, ReviewUpdateRequest req, UserPrincipal user) {
        Review r = find(id);
        if (!r.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("You can only edit your own reviews");
        }
        r.setRating(req.rating());
        r.setTitle(req.title());
        r.setBody(req.body());
        reviewRepository.flush();
        recalculate(r.getTargetType(), r.getTargetId());
        return toDto(r);
    }

    @Transactional
    public void delete(Long id, UserPrincipal user) {
        Review r = find(id);
        if (!r.getUser().getId().equals(user.getId()) && !user.isAdmin()) {
            throw new ForbiddenException("You can only delete your own reviews");
        }
        reviewRepository.delete(r);
        reviewRepository.flush();
        recalculate(r.getTargetType(), r.getTargetId());
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewDto> adminList(ReviewStatus status, int page, int size) {
        return PageResponse.of(reviewRepository.findAll(SearchSpecs.<Review>statusEquals(status), PageRequest.of(Math.max(page, 0),
                Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt"))), this::toDto);
    }

    @Transactional
    public ReviewDto moderate(Long id, ReviewStatus status) {
        Review r = find(id);
        r.setStatus(status);
        reviewRepository.flush();
        recalculate(r.getTargetType(), r.getTargetId());
        return toDto(r);
    }

    private Object[] aggregate(ReviewTargetType type, Long id) {
        List<Object[]> rows = reviewRepository.aggregate(type, id);
        Object[] row = rows.isEmpty() ? new Object[]{null, 0L} : rows.get(0);
        BigDecimal avg = row[0] == null ? BigDecimal.ZERO
                : BigDecimal.valueOf(((Number) row[0]).doubleValue()).setScale(2, RoundingMode.HALF_UP);
        long count = row[1] == null ? 0 : ((Number) row[1]).longValue();
        return new Object[]{avg, count};
    }

    /** Keeps the denormalised rating/reviewCount on the target in sync (only when it has user reviews). */
    private void recalculate(ReviewTargetType type, Long id) {
        Object[] agg = aggregate(type, id);
        BigDecimal avg = (BigDecimal) agg[0];
        long count = (Long) agg[1];
        if (count == 0) {
            return; // keep seeded catalogue rating when there are no user reviews
        }
        switch (type) {
            case DESTINATION -> destinationRepository.findById(id).ifPresent(d -> {
                d.setRating(avg);
                d.setReviewCount((int) count);
            });
            case HOTEL -> hotelRepository.findById(id).ifPresent(h -> {
                h.setRating(avg);
                h.setReviewCount((int) count);
            });
            case ACTIVITY -> activityRepository.findById(id).ifPresent(a -> {
                a.setRating(avg);
                a.setReviewCount((int) count);
            });
        }
    }

    private String targetName(ReviewTargetType type, Long id) {
        return switch (type) {
            case DESTINATION -> destinationRepository.findById(id).map(d -> d.getName())
                    .orElseThrow(() -> NotFoundException.of("Destination", id));
            case HOTEL -> hotelRepository.findById(id).map(h -> h.getName())
                    .orElseThrow(() -> NotFoundException.of("Hotel", id));
            case ACTIVITY -> activityRepository.findById(id).map(a -> a.getName())
                    .orElseThrow(() -> NotFoundException.of("Activity", id));
        };
    }

    private ReviewDto toDto(Review r) {
        String name;
        try {
            name = targetName(r.getTargetType(), r.getTargetId());
        } catch (NotFoundException e) {
            name = "(removed)";
        }
        return new ReviewDto(r.getId(), r.getUser().getId(), r.getUser().getFullName(), r.getUser().getAvatarUrl(),
                r.getTargetType(), r.getTargetId(), name, r.getRating(), r.getTitle(), r.getBody(), r.getStatus(),
                r.getCreatedAt(), r.getUpdatedAt());
    }

    private Review find(Long id) {
        return reviewRepository.findById(id).orElseThrow(() -> NotFoundException.of("Review", id));
    }
}
