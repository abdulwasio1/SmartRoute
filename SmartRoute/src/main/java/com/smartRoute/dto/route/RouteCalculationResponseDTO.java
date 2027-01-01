package com.smartRoute.dto.route;

import java.math.BigDecimal;
import java.util.List;

public record RouteCalculationResponseDTO(

        Integer vehicleId,
        String vehicleName,
        String vehicleType,

        RouteStatus status,
        boolean journeyPossible,

        Double totalDistanceKm,
        Double drivingDurationMinutes,

        BigDecimal initialEnergy,
        BigDecimal totalConsumedEnergy,
        BigDecimal totalReplenishedEnergy,
        BigDecimal remainingEnergy,

        String energyUnit,

        RoutePointDTO origin,
        RoutePointDTO destination,

        int candidateStations,
        int selectedStations,
        boolean selectionLimited,

        List<ChargingStopDTO> chargingStops,
        List<RouteLegDTO> legs,
        List<RoutePointDTO> geometry,

        List<String> warnings,
        String message

) {
    public RouteCalculationResponseDTO {
        chargingStops = List.copyOf(chargingStops);
        legs = List.copyOf(legs);
        geometry = List.copyOf(geometry);
        warnings = List.copyOf(warnings);
    }
}