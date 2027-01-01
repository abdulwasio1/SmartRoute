
package com.smartRoute.entity;

import jakarta.persistence.Embeddable;
import jakarta.persistence.Column;
import lombok.Getter;
import lombok.Setter;

@Embeddable
@Getter
@Setter
public class StationPaymentOption {

    @Column(name = "option_id", length = 50)
    private String id;

    @Column(name = "option_label", length = 100)
    private String label;

    public StationPaymentOption() {
    }
}
