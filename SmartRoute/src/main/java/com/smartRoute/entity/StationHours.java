
package com.smartRoute.entity;

import jakarta.persistence.Embeddable;
import jakarta.persistence.Column;
import lombok.Getter;
import lombok.Setter;

@Embeddable
@Getter
@Setter
public class StationHours {

    private Boolean open24h;

    @Column(name = "opening_from")
    private String from;

    @Column(name = "opening_to")
    private String to;

    @Column(columnDefinition = "TEXT")
    private String text;

    public StationHours() {
    }
}
