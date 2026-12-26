//package com.smartRoute.dto;
//
//import com.smartRoute.entity.*;
//
//import java.math.BigDecimal;
//
//public class vehicleResponse {
//    private final int id;
//    private final String name;
//    private final vehicleType type;
//
//    private final BigDecimal batteryCapacityKwh;
//    private final BigDecimal energyConsumptionKwhPerKm;
//
//    private final BigDecimal fuelTankCapacityLitres;
//    private final BigDecimal fuelConsumptionKmPerLitre;
//
//    private final String fuelType;
//
//    public vehicleResponse(int id, String name, vehicleType type,
//                           BigDecimal batteryCapacityKwh, BigDecimal energyConsumptionKwhPerKm,
//                           BigDecimal fuelTankCapacityLitres, BigDecimal fuelConsumptionKmPerLitre,
//                           String fuelType) {
//        this.id = id;
//        this.name = name;
//        this.type = type;
//        this.batteryCapacityKwh = batteryCapacityKwh;
//        this.energyConsumptionKwhPerKm = energyConsumptionKwhPerKm;
//        this.fuelTankCapacityLitres = fuelTankCapacityLitres;
//        this.fuelConsumptionKmPerLitre = fuelConsumptionKmPerLitre;
//        this.fuelType = fuelType;
//    }
//
//    public int getId() {
//        return id;
//    }
//
//    public String getName() {
//        return name;
//    }
//
//    public vehicleType getType() {
//        return type;
//    }
//
//    public BigDecimal getBatteryCapacityKwh() {
//        return batteryCapacityKwh;
//    }
//
//    public BigDecimal getEnergyConsumptionKwhPerKm() {
//        return energyConsumptionKwhPerKm;
//    }
//
//    public BigDecimal getFuelTankCapacityLitres() {
//        return fuelTankCapacityLitres;
//    }
//
//    public BigDecimal getFuelConsumptionKmPerLitre() {
//        return fuelConsumptionKmPerLitre;
//    }
//
//    public String getFuelType() {
//        return fuelType;
//    }
//}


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

