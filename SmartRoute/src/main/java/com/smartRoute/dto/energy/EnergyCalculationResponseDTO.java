package com.smartRoute.dto.energy;

import java.math.BigDecimal;

public class EnergyCalculationResponseDTO {

    private String vehicleType;

    private BigDecimal availableEnergy;
    private BigDecimal requiredEnergy;
    private BigDecimal remainingEnergy;

    private BigDecimal reachableDistanceKm;

    private boolean journeyPossible;

    private String energyUnit;

    public EnergyCalculationResponseDTO() {
    }

    public EnergyCalculationResponseDTO(
            String vehicleType,
            BigDecimal availableEnergy,
            BigDecimal requiredEnergy,
            BigDecimal remainingEnergy,
            BigDecimal reachableDistanceKm,
            boolean journeyPossible,
            String energyUnit) {

        this.vehicleType = vehicleType;
        this.availableEnergy = availableEnergy;
        this.requiredEnergy = requiredEnergy;
        this.remainingEnergy = remainingEnergy;
        this.reachableDistanceKm = reachableDistanceKm;
        this.journeyPossible = journeyPossible;
        this.energyUnit = energyUnit;
    }

    public String getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(String vehicleType) {
        this.vehicleType = vehicleType;
    }

    public BigDecimal getAvailableEnergy() {
        return availableEnergy;
    }

    public void setAvailableEnergy(BigDecimal availableEnergy) {
        this.availableEnergy = availableEnergy;
    }

    public BigDecimal getRequiredEnergy() {
        return requiredEnergy;
    }

    public void setRequiredEnergy(BigDecimal requiredEnergy) {
        this.requiredEnergy = requiredEnergy;
    }

    public BigDecimal getRemainingEnergy() {
        return remainingEnergy;
    }

    public void setRemainingEnergy(BigDecimal remainingEnergy) {
        this.remainingEnergy = remainingEnergy;
    }

    public BigDecimal getReachableDistanceKm() {
        return reachableDistanceKm;
    }

    public void setReachableDistanceKm(BigDecimal reachableDistanceKm) {
        this.reachableDistanceKm = reachableDistanceKm;
    }

    public boolean isJourneyPossible() {
        return journeyPossible;
    }

    public void setJourneyPossible(boolean journeyPossible) {
        this.journeyPossible = journeyPossible;
    }

    public String getEnergyUnit() {
        return energyUnit;
    }

    public void setEnergyUnit(String energyUnit) {
        this.energyUnit = energyUnit;
    }
}