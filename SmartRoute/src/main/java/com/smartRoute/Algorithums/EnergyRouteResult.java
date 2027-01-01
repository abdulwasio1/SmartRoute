package com.smartRoute.Algorithums;

import java.math.BigDecimal;
import java.util.List;

public record EnergyRouteResult(
        boolean journeyPossible,
        List<GraphNode> path,
        List<EnergyRouteLeg> legs,
        List<GraphNode> chargingStops,
        double totalDistanceMeters,
        double totalDurationSeconds,
        BigDecimal initialEnergyKwh,
        BigDecimal totalConsumedEnergyKwh,
        BigDecimal totalChargedEnergyKwh,
        BigDecimal remainingEnergyKwh,
        String message
) {
    public EnergyRouteResult {
        path = List.copyOf(path);
        legs = List.copyOf(legs);
        chargingStops = List.copyOf(chargingStops);
    }
}