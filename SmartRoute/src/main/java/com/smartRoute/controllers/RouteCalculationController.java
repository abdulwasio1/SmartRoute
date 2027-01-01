package com.smartRoute.controllers;

import com.smartRoute.dto.route.RouteCalculationRequestDTO;
import com.smartRoute.dto.route.RouteCalculationResponseDTO;
import com.smartRoute.services.RouteCalculationService;

import com.smartRoute.services.ChargerAnalysisService;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/routes")
public class RouteCalculationController {

    private final RouteCalculationService routeService;

    private final ChargerAnalysisService analysis;

    @PostMapping("/chargers")
    public ChargerAnalysisService.Analysis chargers(@Valid @RequestBody ChargerAnalysisService.Input input) {
        return analysis.analyze(input);
    }

    public RouteCalculationController(ChargerAnalysisService analysis,
                                      RouteCalculationService routeService) {

        this.analysis = analysis;
        this.routeService = routeService;
    }

    @PostMapping("/calculate")
    public ResponseEntity<RouteCalculationResponseDTO>
    calculateRoute(
            @Valid @RequestBody
            RouteCalculationRequestDTO request) {

        return ResponseEntity.ok(
                routeService.calculateRoute(request)
        );
    }
}