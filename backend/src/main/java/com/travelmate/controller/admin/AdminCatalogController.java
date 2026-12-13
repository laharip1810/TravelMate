package com.travelmate.controller.admin;

import com.travelmate.dto.ActivityDtos.ActivityDto;
import com.travelmate.dto.ActivityDtos.ActivityRequest;
import com.travelmate.dto.DestinationDtos.*;
import com.travelmate.dto.HotelDtos.HotelDto;
import com.travelmate.dto.HotelDtos.HotelRequest;
import com.travelmate.dto.TransportDtos.ProviderDto;
import com.travelmate.dto.TransportDtos.ProviderRequest;
import com.travelmate.exception.BadRequestException;
import com.travelmate.security.UserPrincipal;
import com.travelmate.service.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Tag(name = "Admin catalogue & import")
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminCatalogController {
    private static final long MAX_IMPORT_BYTES = 5L * 1024 * 1024;

    private final DestinationService destinationService;
    private final ActivityService activityService;
    private final HotelService hotelService;
    private final TransportService transportService;
    private final ImportService importService;

    // ---- states & union territories (descriptive fields only)
    @PutMapping("/states/{id}")
    public StateDto updateState(@PathVariable Long id, @Valid @RequestBody StateRequest req) {
        return destinationService.updateState(id, req);
    }

    // ---- destinations
    @PostMapping("/destinations")
    @ResponseStatus(HttpStatus.CREATED)
    public DestinationDto createDestination(@Valid @RequestBody DestinationRequest req) {
        return destinationService.create(req);
    }

    @PutMapping("/destinations/{id}")
    public DestinationDto updateDestination(@PathVariable Long id, @Valid @RequestBody DestinationRequest req) {
        return destinationService.update(id, req);
    }

    @DeleteMapping("/destinations/{id}")
    public ResponseEntity<Void> deleteDestination(@PathVariable Long id) {
        destinationService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ---- attractions
    @PostMapping("/attractions")
    @ResponseStatus(HttpStatus.CREATED)
    public AttractionDto createAttraction(@Valid @RequestBody AttractionRequest req) {
        return destinationService.createAttraction(req);
    }

    @PutMapping("/attractions/{id}")
    public AttractionDto updateAttraction(@PathVariable Long id, @Valid @RequestBody AttractionRequest req) {
        return destinationService.updateAttraction(id, req);
    }

    @DeleteMapping("/attractions/{id}")
    public ResponseEntity<Void> deleteAttraction(@PathVariable Long id) {
        destinationService.deleteAttraction(id);
        return ResponseEntity.noContent().build();
    }

    // ---- activities
    @PostMapping("/activities")
    @ResponseStatus(HttpStatus.CREATED)
    public ActivityDto createActivity(@Valid @RequestBody ActivityRequest req) {
        return activityService.create(req);
    }

    @PutMapping("/activities/{id}")
    public ActivityDto updateActivity(@PathVariable Long id, @Valid @RequestBody ActivityRequest req) {
        return activityService.update(id, req);
    }

    @DeleteMapping("/activities/{id}")
    public ResponseEntity<Void> deleteActivity(@PathVariable Long id) {
        activityService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ---- hotels
    @PostMapping("/hotels")
    @ResponseStatus(HttpStatus.CREATED)
    public HotelDto createHotel(@AuthenticationPrincipal UserPrincipal admin, @Valid @RequestBody HotelRequest req) {
        return hotelService.create(req, admin, true);
    }

    @PutMapping("/hotels/{id}")
    public HotelDto updateHotel(@AuthenticationPrincipal UserPrincipal admin, @PathVariable Long id,
                                @Valid @RequestBody HotelRequest req) {
        return hotelService.update(id, req, admin, true);
    }

    @DeleteMapping("/hotels/{id}")
    public ResponseEntity<Void> deleteHotel(@AuthenticationPrincipal UserPrincipal admin, @PathVariable Long id) {
        hotelService.delete(id, admin, true);
        return ResponseEntity.noContent().build();
    }

    // ---- transport providers
    @PostMapping("/transport")
    @ResponseStatus(HttpStatus.CREATED)
    public ProviderDto createTransport(@Valid @RequestBody ProviderRequest req) {
        return transportService.create(req);
    }

    @PutMapping("/transport/{id}")
    public ProviderDto updateTransport(@PathVariable Long id, @Valid @RequestBody ProviderRequest req) {
        return transportService.update(id, req);
    }

    @DeleteMapping("/transport/{id}")
    public ResponseEntity<Void> deleteTransport(@PathVariable Long id) {
        transportService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ---- bulk import (CSV or JSON)
    @PostMapping(value = "/import/{entity}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportResult importFile(@PathVariable String entity, @RequestParam("file") MultipartFile file,
                                   @RequestParam(defaultValue = "false") boolean dryRun) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("EMPTY_FILE", "Choose a CSV or JSON file to import");
        }
        if (file.getSize() > MAX_IMPORT_BYTES) {
            throw new BadRequestException("FILE_TOO_LARGE", "Import files must be 5 MB or smaller");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        String format = name.endsWith(".json") ? "json" : name.endsWith(".csv") ? "csv" : null;
        return importService.importData(entity, new String(file.getBytes(), StandardCharsets.UTF_8), format, dryRun);
    }

    /** Same as the file upload, for API clients that post the text directly. */
    @PostMapping(value = "/import/{entity}", consumes = {"text/csv", MediaType.TEXT_PLAIN_VALUE, MediaType.APPLICATION_JSON_VALUE})
    public ImportResult importBody(@PathVariable String entity, @RequestBody String body,
                                   @RequestHeader(value = "Content-Type", required = false) String contentType,
                                   @RequestParam(defaultValue = "false") boolean dryRun) {
        String format = contentType != null && contentType.contains("json") ? "json" : "csv";
        return importService.importData(entity, body, format, dryRun);
    }
}
