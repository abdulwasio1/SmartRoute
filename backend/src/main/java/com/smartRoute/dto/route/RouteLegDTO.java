package com.smartRoute.dto.route;

import java.math.BigDecimal;
import java.util.List;

public record RouteLegDTO(
        String sourceNodeId,
        String destinationNodeId,
        double distanceKm,
        double drivingDurationMinutes,
        BigDecimal departureEnergy,
        BigDecimal consumedEnergy,
        BigDecimal arrivalEnergy,
        BigDecimal replenishedEnergy,
        List<RoutePointDTO> geometry
) {
    public RouteLegDTO {
        geometry = List.copyOf(geometry);
    }
}