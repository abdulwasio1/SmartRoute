
package com.smartRoute.controllers;

import com.smartRoute.dto.energy.EnergyCalculationRequestDTO;
import com.smartRoute.dto.energy.EnergyCalculationResponseDTO;
import com.smartRoute.services.EnergyCalculationService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/energy")
public class EnergyCalculationController {

    private final EnergyCalculationService energyCalculationService;

    public EnergyCalculationController(
            EnergyCalculationService energyCalculationService) {

        this.energyCalculationService = energyCalculationService;
    }

    @PostMapping("/calculate")
    public ResponseEntity<EnergyCalculationResponseDTO> calculateEnergy(
            @Valid @RequestBody EnergyCalculationRequestDTO request) {

        EnergyCalculationResponseDTO response =
                energyCalculationService.calculateEnergy(request);

        return ResponseEntity.ok(response);
    }
}
