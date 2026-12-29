
package com.smartRoute.entity;

import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Embeddable
@Getter
@Setter
public class StationPrice {

    private BigDecimal amount;

    private String currency;

    private String per;

    public StationPrice() {
    }
}
