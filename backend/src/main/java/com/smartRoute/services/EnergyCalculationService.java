
package com.smartRoute.services;

import com.smartRoute.dto.energy.EnergyCalculationRequestDTO;
import com.smartRoute.dto.energy.EnergyCalculationResponseDTO;
import com.smartRoute.entity.vehicle;
import com.smartRoute.entity.vehicleType;
import com.smartRoute.repository.vehicleRepo;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class EnergyCalculationService {

    private final vehicleRepo vehicleRepository;

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final int SCALE = 2;

    public EnergyCalculationService(vehicleRepo vehicleRepository) {
        this.vehicleRepository = vehicleRepository;
    }

    // Main method: calculates energy requirements for a vehicle
    public EnergyCalculationResponseDTO calculateEnergy(
            EnergyCalculationRequestDTO request) {

        if (request == null) {
            throw new IllegalArgumentException("Request cannot be null");
        }

        vehicle selectedVehicle = getVehicle(request.getVehicleId());

        BigDecimal percentage = request.getCurrentEnergyPercentage();
        BigDecimal distance = request.getDistanceKm();

        validateRequestValues(percentage, distance);

        if (selectedVehicle.getType() == null) {
            throw new IllegalStateException("Vehicle type is not configured");
        }

        if (selectedVehicle.getType() == vehicleType.ELECTRIC) {
            return calculateElectricEnergy(
                    selectedVehicle, percentage, distance
            );
        }

        if (selectedVehicle.getType() == vehicleType.PETROL) {
            return calculatePetrolEnergy(
                    selectedVehicle, percentage, distance
            );
        }

        throw new IllegalStateException("Unsupported vehicle type");
    }

    // Retrieves vehicle specifications from the database
    private vehicle getVehicle(Integer vehicleId) {

        if (vehicleId == null || vehicleId <= 0) {
            throw new IllegalArgumentException("Valid vehicle ID is required");
        }

        return vehicleRepository.findById(vehicleId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Vehicle not found with ID: " + vehicleId
                        )
                );
    }

    // Validates the calculation inputs
    private void validateRequestValues(
            BigDecimal percentage,
            BigDecimal distance) {

        if (percentage == null
                || percentage.compareTo(ZERO) < 0
                || percentage.compareTo(HUNDRED) > 0) {

            throw new IllegalArgumentException(
                    "Energy percentage must be between 0 and 100"
            );
        }

        if (distance == null || distance.compareTo(ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Distance must be greater than zero"
            );
        }
    }

    // EV calculation
    private EnergyCalculationResponseDTO calculateElectricEnergy(
            vehicle selectedVehicle,
            BigDecimal percentage,
            BigDecimal distance) {

        BigDecimal batteryCapacity = selectedVehicle.getBatteryCapacityKwh();
        BigDecimal consumption = selectedVehicle.getEnergyConsumptionKwhPerKm();

        validatePositiveSpecification(
                batteryCapacity, "Battery capacity"
        );

        validatePositiveSpecification(
                consumption, "EV energy consumption"
        );

        // Available battery energy
        BigDecimal availableEnergy = batteryCapacity
                .multiply(percentage)
                .divide(HUNDRED, 8, RoundingMode.HALF_UP);

        // Energy required for the journey
        BigDecimal requiredEnergy = distance.multiply(consumption);

        // Check whether the journey is possible
        boolean journeyPossible =
                availableEnergy.compareTo(requiredEnergy) >= 0;

        // Remaining energy cannot be negative
        BigDecimal remainingEnergy = journeyPossible
                ? availableEnergy.subtract(requiredEnergy)
                : ZERO;

        // Maximum distance possible with available battery
        BigDecimal reachableDistance = availableEnergy.divide(
                consumption, 8, RoundingMode.HALF_UP
        );

        return new EnergyCalculationResponseDTO(
                selectedVehicle.getType().name(),
                round(availableEnergy),
                round(requiredEnergy),
                round(remainingEnergy),
                round(reachableDistance),
                journeyPossible,
                "kWh"
        );
    }

    // Petrol calculation
    private EnergyCalculationResponseDTO calculatePetrolEnergy(
            vehicle selectedVehicle,
            BigDecimal percentage,
            BigDecimal distance) {

        BigDecimal tankCapacity = selectedVehicle.getFuelTankCapacityLitres();
        BigDecimal efficiency = selectedVehicle.getFuelConsumptionKmPerLitres();

        validatePositiveSpecification(
                tankCapacity, "Fuel tank capacity"
        );

        validatePositiveSpecification(
                efficiency, "Fuel efficiency"
        );

        // Available fuel in litres
        BigDecimal availableEnergy = tankCapacity
                .multiply(percentage)
                .divide(HUNDRED, 8, RoundingMode.HALF_UP);

        // Fuel required for the journey
        BigDecimal requiredEnergy = distance.divide(
                efficiency, 8, RoundingMode.HALF_UP
        );

        // Calculate maximum reachable distance
        BigDecimal reachableDistance = availableEnergy.multiply(efficiency);

        // Compare reachable distance with requested distance
        boolean journeyPossible =
                reachableDistance.compareTo(distance) >= 0;

        // Remaining fuel cannot be negative
        BigDecimal remainingEnergy = journeyPossible
                ? availableEnergy.subtract(requiredEnergy)
                : ZERO;

        return new EnergyCalculationResponseDTO(
                selectedVehicle.getType().name(),
                round(availableEnergy),
                round(requiredEnergy),
                round(remainingEnergy),
                round(reachableDistance),
                journeyPossible,
                "litres"
        );
    }

    // Validates vehicle specifications stored in the database
    private void validatePositiveSpecification(
            BigDecimal value,
            String fieldName) {

        if (value == null || value.compareTo(ZERO) <= 0) {
            throw new IllegalStateException(
                    fieldName + " must be configured with a positive value"
            );
        }
    }

    // Rounds values for the API response
    private BigDecimal round(BigDecimal value) {
        return value.setScale(SCALE, RoundingMode.HALF_UP);
    }
}
