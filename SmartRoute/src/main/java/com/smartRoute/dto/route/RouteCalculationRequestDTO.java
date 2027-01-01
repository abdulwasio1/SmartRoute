package com.smartRoute.dto.route;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record RouteCalculationRequestDTO(

        @NotNull(message = "Vehicle ID is required")
        @Positive(message = "Vehicle ID must be positive")
        Integer vehicleId,

        @NotNull(message = "Energy percentage is required")
        @DecimalMin(value = "0", message = "Minimum energy is 0%")
        @DecimalMax(value = "100", message = "Maximum energy is 100%")
        BigDecimal currentEnergyPercentage,

        @NotNull(message = "Start latitude is required")
        @DecimalMin("-90")
        @DecimalMax("90")
        BigDecimal startLatitude,

        @NotNull(message = "Start longitude is required")
        @DecimalMin("-180")
        @DecimalMax("180")
        BigDecimal startLongitude,

        @NotNull(message = "Destination latitude is required")
        @DecimalMin("-90")
        @DecimalMax("90")
        BigDecimal destinationLatitude,

        @NotNull(message = "Destination longitude is required")
        @DecimalMin("-180")
        @DecimalMax("180")
        BigDecimal destinationLongitude,

        @DecimalMin(value = "1", message = "Minimum radius is 1 km")
        @DecimalMax(value = "30", message = "Maximum radius is 30 km")
        BigDecimal radiusKm,
        Boolean preferFewestStops,
        java.util.List<@NotNull @Positive Long> viaStationIds,
        @Min(0) @Max(100) Integer reservePercent

) {
    public RouteCalculationRequestDTO(Integer id, BigDecimal level, BigDecimal startLat,
                                      BigDecimal startLng, BigDecimal destLat, BigDecimal destLng, BigDecimal radius) {
        this(id, level, startLat, startLng, destLat, destLng, radius, false);
    }

    public RouteCalculationRequestDTO(Integer id, BigDecimal level, BigDecimal startLat,
                                      BigDecimal startLng, BigDecimal destLat, BigDecimal destLng, BigDecimal radius, Boolean fewest) {
        this(id, level, startLat, startLng, destLat, destLng, radius, fewest, null, 0);
    }

    public int reserve() { return reservePercent == null ? 0 : reservePercent; }
    public java.util.List<Long> pins() {
        return viaStationIds == null ? java.util.List.of() : viaStationIds;
    }

    public double effectiveRadiusKm() {
        return radiusKm == null ? 10.0 : radiusKm.doubleValue();
    }
}