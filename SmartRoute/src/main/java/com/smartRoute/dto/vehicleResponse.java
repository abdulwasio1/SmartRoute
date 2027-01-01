package com.smartRoute.dto;

import com.smartRoute.entity.*;
import lombok.Getter;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;

@Getter
@AllArgsConstructor
public class vehicleResponse {

    private final int id;
    private final String name;
    private final vehicleType type;

    private final BigDecimal batteryCapacityKwh;
    private final BigDecimal energyConsumptionKwhPerKm;

    private final BigDecimal fuelTankCapacityLitres;
    private final BigDecimal fuelConsumptionKmPerLitre;

    private final String fuelType;
}

