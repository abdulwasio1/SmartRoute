package com.smartRoute.Algorithums;

import java.math.BigDecimal;

public record EnergyState(
        GraphNode node,
        double totalDistanceMeters,
        double totalDurationSeconds,
        BigDecimal arrivalEnergyKwh,
        BigDecimal departureEnergyKwh,
        EnergyState previous
) {
}