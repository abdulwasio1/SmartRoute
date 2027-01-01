
package com.smartRoute.intergrations.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;


@Getter
@Setter
public class PakEvChargerDTO {

    private String id;
    private String name;
    private String type;
    private String city;
    private String address;

    private Double lat;
    private Double lng;

    private List<String> connectors;

    private BigDecimal powerKw;
    private String speed;
    private PriceDTO price;
    private PriceDTO solarPrice;

    private HoursDTO hours;

    private String status;
    private Boolean bookable;

    private List<PaymentOptionDTO> paymentOptions;

    private String operator;
    private String source;

    private BigDecimal rating;
    private Integer reviewCount;

    private String url;
    private String directionsUrl;

    public PakEvChargerDTO() {
    }
}
