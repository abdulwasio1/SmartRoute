
package com.smartRoute.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StationRequestDTO {

    @NotBlank(message = "Station name is required")
    @Size(max = 255)
    private String name;

    @NotBlank(message = "Station type is required")
    @Size(max = 50)
    private String type;

    @NotBlank(message = "City is required")
    @Size(max = 100)
    private String city;

    @NotBlank(message = "Address is required")
    private String address;

    @NotNull(message = "Latitude is required")
    @DecimalMin("-90") @DecimalMax("90")
    private Double latitude;

    @NotNull(message = "Longitude is required")
    @DecimalMin("-180") @DecimalMax("180")
    private Double longitude;

    @PositiveOrZero
    @Digits(integer = 6, fraction = 2)
    private BigDecimal powerKw;

    @Size(max = 50)
    private String speed;

    @Size(max = 50)
    private String status;

    @Size(max = 255)
    private String operator;

    @Size(max = 100)
    private String source;

    @PositiveOrZero
    @Digits(integer = 8, fraction = 2)
    private BigDecimal price;

    private Boolean bookable;

    @PositiveOrZero
    @Digits(integer = 1, fraction = 2)
    private BigDecimal rating;

    @PositiveOrZero
    private Integer reviewCount;

    @Size(max = 500, message = "Source URL cannot exceed 500 characters")
    private String sourceUrl;

}
