package com.smartRoute.dto.energy;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public class EnergyCalculationRequestDTO {

    @NotNull(message = "Vehicle ID is required")
    @Positive(message = "Vehicle ID must be positive")
    private Integer vehicleId;

    @NotNull(message = "Current energy percentage is required")
    @DecimalMin(value = "0.0", message = "Energy percentage cannot be below 0")
    @DecimalMax(value = "100.0", message = "Energy percentage cannot exceed 100")
    private BigDecimal currentEnergyPercentage;

    @NotNull(message = "Distance is required")
    @Positive(message = "Distance must be greater than zero")
    private BigDecimal distanceKm;

    public EnergyCalculationRequestDTO() {
    }

    public EnergyCalculationRequestDTO(Integer vehicleId,
                                       BigDecimal currentEnergyPercentage,
                                       BigDecimal distanceKm) {
        this.vehicleId = vehicleId;
        this.currentEnergyPercentage = currentEnergyPercentage;
        this.distanceKm = distanceKm;
    }

    public Integer getVehicleId() {
        return vehicleId;
    }

    public void setVehicleId(Integer vehicleId) {
        this.vehicleId = vehicleId;
    }

    public BigDecimal getCurrentEnergyPercentage() {
        return currentEnergyPercentage;
    }

    public void setCurrentEnergyPercentage(BigDecimal currentEnergyPercentage) {
        this.currentEnergyPercentage = currentEnergyPercentage;
    }

    public BigDecimal getDistanceKm() {
        return distanceKm;
    }

    public void setDistanceKm(BigDecimal distanceKm) {
        this.distanceKm = distanceKm;
    }
}