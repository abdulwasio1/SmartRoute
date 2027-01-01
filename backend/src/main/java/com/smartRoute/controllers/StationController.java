
package com.smartRoute.controllers;

import com.smartRoute.dto.StationRequestDTO;
import com.smartRoute.dto.StationResponseDTO;
import com.smartRoute.dto.StationDetailsDTO;
import com.smartRoute.services.StationService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/stations")
public class StationController {

    private final StationService stationService;

    public StationController(StationService stationService) {
        this.stationService = stationService;
    }

    // Create station
    @PostMapping
    public ResponseEntity<StationResponseDTO> createStation(
            @Valid @RequestBody StationRequestDTO request) {

        StationResponseDTO response =
                stationService.createStation(request);

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.getId())
                .toUri();

        return ResponseEntity.created(location).body(response);
    }

    // Get all stations
    @GetMapping
    public ResponseEntity<List<StationResponseDTO>> getAllStations() {

        List<StationResponseDTO> stations =
                stationService.getAllStations();

        return ResponseEntity.ok(stations);
    }

    // Get station by ID
    @GetMapping("/{id}")
    public ResponseEntity<StationResponseDTO> getStationById(
            @PathVariable Long id) {

        StationResponseDTO response =
                stationService.getStationById(id);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}/details")
    public StationDetailsDTO details(@PathVariable Long id) {
        return stationService.details(id);
    }

    // Update station
    @PutMapping("/{id}")
    public ResponseEntity<StationResponseDTO> updateStation(
            @PathVariable Long id,
            @Valid @RequestBody StationRequestDTO request) {

        StationResponseDTO response =
                stationService.updateStation(id, request);

        return ResponseEntity.ok(response);
    }

    // Delete station
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteStation(
            @PathVariable Long id) {

        stationService.deleteStation(id);

        return ResponseEntity.noContent().build();
    }
}
