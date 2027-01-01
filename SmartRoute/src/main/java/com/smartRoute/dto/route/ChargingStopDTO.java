package com.smartRoute.dto.route;

import java.math.BigDecimal;

public record ChargingStopDTO(
        Long stationId,
        String stationName,
        String city,
        double latitude,
        double longitude,
        BigDecimal powerKw,
        String status,
        BigDecimal arrivalEnergyKwh,
        BigDecimal chargedEnergyKwh,
        BigDecimal departureEnergyKwh
) {}