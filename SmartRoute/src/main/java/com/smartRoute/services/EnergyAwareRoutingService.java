package com.smartRoute.services;

import com.smartRoute.Algorithums.EnergyAwareDijkstra;
import com.smartRoute.Algorithums.EnergyRouteResult;
import com.smartRoute.entity.vehicle;
import com.smartRoute.entity.vehicleType;
import com.smartRoute.repository.vehicleRepo;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class EnergyAwareRoutingService {

    private final vehicleRepo vehicleRepository;
    private final EvGraphService evGraphService;
    private final EnergyAwareDijkstra algorithm;

    public EnergyAwareRoutingService(
            vehicleRepo vehicleRepository,
            EvGraphService evGraphService,
            EnergyAwareDijkstra algorithm) {

        this.vehicleRepository = vehicleRepository;
        this.evGraphService = evGraphService;
        this.algorithm = algorithm;
    }

    public record Result(
            Integer vehicleId,
            String vehicleName,
            int candidateStations,
            int selectedStations,
            boolean selectionLimited,
            EnergyRouteResult route
    ) {}

    public Result calculateRoute(
            Integer vehicleId,
            BigDecimal currentEnergyPercentage,
            double startLatitude,
            double startLongitude,
            double destinationLatitude,
            double destinationLongitude,
            double radiusKm) {

        if (vehicleId == null || vehicleId <= 0) {
            throw new IllegalArgumentException(
                    "Valid vehicle ID is required."
            );
        }

        vehicle selectedVehicle = vehicleRepository
                .findById(vehicleId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Vehicle not found with ID: " + vehicleId
                        )
                );

        return calculateForVehicle(selectedVehicle, currentEnergyPercentage, startLatitude,
                startLongitude, destinationLatitude, destinationLongitude, radiusKm, false);
    }

    // Keep a single vehicle snapshot throughout graph selection and final verification.
    Result calculateForVehicle(vehicle selectedVehicle, BigDecimal currentEnergyPercentage,
                               double startLatitude, double startLongitude, double destinationLatitude,
                               double destinationLongitude, double radiusKm, boolean preferFewestStops) {

        return calculateForVehicle(selectedVehicle, currentEnergyPercentage, startLatitude, startLongitude,
                destinationLatitude, destinationLongitude, radiusKm, preferFewestStops, java.util.List.of(), 0);
    }

    Result calculateForVehicle(vehicle selectedVehicle, BigDecimal currentEnergyPercentage,
                               double startLatitude, double startLongitude, double destinationLatitude,
                               double destinationLongitude, double radiusKm, boolean preferFewestStops,
                               java.util.List<Long> pins, int reservePercent) {
        if (currentEnergyPercentage == null
                || currentEnergyPercentage.signum() < 0
                || currentEnergyPercentage.compareTo(
                BigDecimal.valueOf(100)) > 0) {

            throw new IllegalArgumentException(
                    "Energy percentage must be between 0 and 100."
            );
        }

        if (!vehicleType.isElectric(selectedVehicle.getType())) {
            throw new IllegalArgumentException(
                    "Energy-aware routing currently supports EV vehicles only."
            );
        }

        BigDecimal batteryCapacity =
                selectedVehicle.getBatteryCapacityKwh();

        BigDecimal consumption =
                selectedVehicle.getEnergyConsumptionKwhPerKm();

        if (batteryCapacity == null
                || batteryCapacity.signum() <= 0
                || consumption == null
                || consumption.signum() <= 0) {

            throw new IllegalStateException(
                    "Invalid vehicle energy specifications."
            );
        }

        EvGraphService.Result graphResult =
                pins.isEmpty() ? evGraphService.buildEvGraph(startLatitude, startLongitude,
                        destinationLatitude, destinationLongitude, radiusKm)
                        : evGraphService.buildEvGraph(
                        startLatitude,
                        startLongitude,
                        destinationLatitude,
                        destinationLongitude,
                        radiusKm, pins
                );

        EnergyRouteResult route = algorithm.findRoute(
                graphResult.graph(), graphResult.start(), graphResult.destination(),
                batteryCapacity, consumption, currentEnergyPercentage, preferFewestStops,
                batteryCapacity.multiply(BigDecimal.valueOf(reservePercent, 2)));

        return new Result(
                selectedVehicle.getId(),
                selectedVehicle.getName(),
                graphResult.candidateCount(),
                graphResult.selectedCount(),
                graphResult.selectionLimited(),
                route
        );
    }
}