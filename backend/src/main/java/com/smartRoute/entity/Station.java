
package com.smartRoute.entity;
import java.time.LocalDateTime;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "stations",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_station_external_id",
                        columnNames = "external_id"
                )
        }
)
@Getter
@Setter
public class Station {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    @Column(name = "external_id", length = 36)
    private String externalId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, length = 50)
    private String type;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String address;

    @Column(nullable = false)
    private Double latitude;

    @Column(nullable = false)
    private Double longitude;

    @Column(name = "power_kw", precision = 8, scale = 2)
    private BigDecimal powerKw;

    @Column(length = 50)
    private String speed;

    @Column(length = 50)
    private String status;

    @Column(length = 255)
    private String operator;


    @Column(name = "last_synced_at")
    private LocalDateTime lastSyncedAt;

    @Column(length = 100)
    private String source;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(
                    name = "amount",
                    column = @Column(name = "price_amount", precision = 10, scale = 2)
            ),
            @AttributeOverride(
                    name = "currency",
                    column = @Column(name = "price_currency")
            ),
            @AttributeOverride(
                    name = "per",
                    column = @Column(name = "price_per")
            )
    })
    private StationPrice price;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(
                    name = "amount",
                    column = @Column(name = "solar_price_amount", precision = 10, scale = 2)
            ),
            @AttributeOverride(
                    name = "currency",
                    column = @Column(name = "solar_price_currency")
            ),
            @AttributeOverride(
                    name = "per",
                    column = @Column(name = "solar_price_per")
            )
    })
    private StationPrice solarPrice;

    @Embedded
    private StationHours hours;

    @ElementCollection
    @CollectionTable(
            name = "station_connectors",
            joinColumns = @JoinColumn(name = "station_id")
    )
    @Column(name = "connector")
    private List<String> connectors = new ArrayList<>();

    @ElementCollection
    @CollectionTable(
            name = "station_payment_options",
            joinColumns = @JoinColumn(name = "station_id")
    )
    private List<StationPaymentOption> paymentOptions = new ArrayList<>();

    private Boolean bookable;

    @Column(precision = 3, scale = 2)
    private BigDecimal rating;

    private Integer reviewCount;

    @Column(name = "source_url", length = 500)
    private String sourceUrl;

    @Column(name = "directions_url", length = 500)
    private String directionsUrl;

    public Station() {
    }
}
