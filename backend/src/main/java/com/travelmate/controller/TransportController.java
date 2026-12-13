package com.travelmate.controller;

import com.travelmate.dto.TransportDtos.ProviderDto;
import com.travelmate.dto.TransportDtos.RoutePlanDto;
import com.travelmate.entity.enums.TransportType;
import com.travelmate.service.TransportService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Transport planning (providers and search links, no live data)")
@RestController
@RequestMapping("/api/transport")
@RequiredArgsConstructor
public class TransportController {
    private final TransportService transportService;

    @GetMapping("/providers")
    public List<ProviderDto> providers(@RequestParam(required = false) TransportType type) {
        return transportService.providers(type);
    }

    @GetMapping("/plan")
    public RoutePlanDto plan(@RequestParam String from, @RequestParam String to,
                             @RequestParam(required = false) Double fromLat, @RequestParam(required = false) Double fromLng,
                             @RequestParam(required = false) Double toLat, @RequestParam(required = false) Double toLng) {
        return transportService.plan(from, to, fromLat, fromLng, toLat, toLng);
    }
}
