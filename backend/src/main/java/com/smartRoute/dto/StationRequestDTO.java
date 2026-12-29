
package com.smartRoute.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
    private String name;

    @NotBlank(message = "Station type is required")
    private String type;

    @NotBlank(message = "City is required")
    private String city;

    @NotBlank(message = "Address is required")
    private String address;

    @NotNull(message = "Latitude is required")
    private Double latitude;

    @NotNull(message = "Longitude is required")
    private Double longitude;

    private BigDecimal powerKw;

    private String speed;

    private String status;

    private String operator;

    private String source;

    private BigDecimal price;

    private Boolean bookable;

    private BigDecimal rating;

    private Integer reviewCount;

    @Size(max = 500, message = "Source URL cannot exceed 500 characters")
    private String sourceUrl;

}
