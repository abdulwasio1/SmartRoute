package com.smartRoute.Algorithums;

import java.math.BigDecimal;

public record EnergyRouteLeg(
        GraphNode source,
        GraphNode destination,
        double distanceMeters,
        double durationSeconds,
        BigDecimal departureEnergyKwh,
        BigDecimal consumedEnergyKwh,
        BigDecimal arrivalEnergyKwh,
        BigDecimal chargedEnergyKwh
) {
}