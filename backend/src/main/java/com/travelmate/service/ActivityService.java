package com.travelmate.service;

import com.travelmate.dto.ActivityDtos.ActivityDto;
import com.travelmate.dto.ActivityDtos.ActivityRequest;
import com.travelmate.dto.CommonDtos.PageResponse;
import com.travelmate.entity.Activity;
import com.travelmate.entity.enums.ActivityCategory;
import com.travelmate.exception.NotFoundException;
import com.travelmate.mapper.DtoMapper;
import com.travelmate.repository.ActivityRepository;
import com.travelmate.repository.AttractionRepository;
import com.travelmate.repository.DestinationRepository;
import com.travelmate.repository.spec.SearchSpecs;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ActivityService {
    private static final Map<String, String> SORTS = Map.of("name", "name", "cost", "estimatedCost",
            "duration", "durationHours", "rating", "rating");

    private final ActivityRepository activityRepository;
    private final DestinationRepository destinationRepository;
    private final AttractionRepository attractionRepository;
    private final DestinationService destinationService;

    @Transactional(readOnly = true)
    public PageResponse<ActivityDto> search(String q, Long destinationId, String state, ActivityCategory category,
                                            BigDecimal maxCost, String sort, String direction, int page, int size) {
        String field = SORTS.getOrDefault(sort == null ? "name" : sort, "name");
        Sort.Direction dir = "desc".equalsIgnoreCase(direction) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Long stateId = DestinationService.blankToNull(state) == null ? null : destinationService.resolveState(state).getId();
        PageRequest pr = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 60),
                Sort.by(new Sort.Order(dir, field).nullsLast()).and(Sort.by("id")));
        return PageResponse.of(activityRepository.findAll(SearchSpecs.activities(DestinationService.blankToNull(q),
                destinationId, stateId, category, maxCost), pr), a -> DtoMapper.toActivityDto(a, null));
    }

    public Activity find(Long id) {
        return activityRepository.findById(id).orElseThrow(() -> NotFoundException.of("Activity", id));
    }

    @Transactional(readOnly = true)
    public ActivityDto get(Long id) {
        return DtoMapper.toActivityDto(find(id), null);
    }

    @Transactional
    public ActivityDto create(ActivityRequest req) {
        Activity a = new Activity();
        apply(a, req);
        return DtoMapper.toActivityDto(activityRepository.save(a), null);
    }

    @Transactional
    public ActivityDto update(Long id, ActivityRequest req) {
        Activity a = find(id);
        apply(a, req);
        return DtoMapper.toActivityDto(a, null);
    }

    @Transactional
    public void delete(Long id) {
        activityRepository.delete(find(id));
    }

    private void apply(Activity a, ActivityRequest r) {
        a.setDestination(destinationRepository.findById(r.destinationId())
                .orElseThrow(() -> NotFoundException.of("Destination", r.destinationId())));
        a.setAttraction(r.attractionId() == null ? null : attractionRepository.findById(r.attractionId())
                .orElseThrow(() -> NotFoundException.of("Attraction", r.attractionId())));
        a.setName(r.name().trim());
        a.setDescription(r.description());
        a.setCategory(r.category());
        a.setDurationHours(r.durationHours());
        a.setEstimatedCost(r.estimatedCost());
        a.setCurrency(r.currency() == null ? "INR" : r.currency());
        a.setCostIsEstimate(true);
        a.setBestTime(r.bestTime());
        a.setTags(r.tags() == null ? new ArrayList<>() : new ArrayList<>(r.tags()));
    }
}
