package com.smartRoute.controllers;
import com.smartRoute.dto.*;
import com.smartRoute.entity.*;
import com.smartRoute.services.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/vehicle")
public class vehicleController {
    private final vehicleService service;

    public vehicleController(vehicleService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<vehicleResponse> createVehicle(@Valid  @RequestBody vehicleRequest request) {
        vehicleResponse response = service.createVehicle(request);
        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.getId())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    public ResponseEntity<List<vehicleResponse>> getAllVehicles() {

        List<vehicleResponse> vehicles = service.getAllVehicles();

        return ResponseEntity.ok(vehicles);
    }

    @GetMapping("/{id}")
    public ResponseEntity<vehicleResponse> getVehicleByID(@PathVariable int id){
        vehicleResponse response = service.findVehicleByID(id);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<vehicleResponse> updateVehicle(
            @PathVariable int id,
            @Valid @RequestBody vehicleRequest request) {

        vehicleResponse response =
                service.updateVehicle(id, request);

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteVehicle(@PathVariable int id) {

        service.deleteVehicle(id);

        return ResponseEntity.noContent().build();
    }


    //User Interface --> controller --> service --> Repo --> Database and then return back to User Interface

}
