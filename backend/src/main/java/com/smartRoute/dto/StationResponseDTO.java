
package com.smartRoute.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StationResponseDTO {

    private Long id;
    private String externalId;
    private String name;
    private String type;
    private String city;
    private String address;
    private Double latitude;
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
    private String sourceUrl;


}
