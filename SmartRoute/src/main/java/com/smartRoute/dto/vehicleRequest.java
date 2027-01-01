package com.smartRoute.dto;

import com.smartRoute.entity.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class vehicleRequest {

    // Request DTO: receives data from the client.
    // No ID is required because the database generates it.

    @NotBlank(message = "Vehicle Name cannot be null")
    @Size(max = 255)
    private String name;

    @NotNull(message = "Vehicle type cannot be null")
    private vehicleType type;

    @DecimalMin(value = "0.0", inclusive = false,
            message = "Value must be greater than 0")
    @Digits(integer = 12, fraction = 2)
    private BigDecimal batteryCapacityKwh;

    @DecimalMin(value = "0.0", inclusive = false,
            message = "Value must be greater than 0")
    @Digits(integer = 7, fraction = 3)
    private BigDecimal energyConsumptionKwhPerKm;

    @DecimalMin(value = "0.0", inclusive = false,
            message = "Value must be greater than 0")
    @Digits(integer = 12, fraction = 2)
    private BigDecimal fuelTankCapacityLitres;

    @DecimalMin(value = "0.0", inclusive = false,
            message = "Value must be greater than 0")
    @Digits(integer = 12, fraction = 2)
    private BigDecimal fuelConsumptionKmPerLitre;

    @Size(max = 255)
    private String fuelType;
}

