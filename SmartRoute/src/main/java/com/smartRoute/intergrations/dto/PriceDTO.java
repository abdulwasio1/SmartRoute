
package com.smartRoute.intergrations.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
@Getter
@Setter
public class PriceDTO {

    private BigDecimal amount;
    private String currency;
    private String per;

    public PriceDTO() {
    }

    // Generate getters and setters using IntelliJ.
}
