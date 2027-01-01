package com.smartRoute.intergrations.pakev;

import com.smartRoute.entity.*;
import com.smartRoute.intergrations.dto.PakEvChargerDTO;
import com.smartRoute.intergrations.dto.PakEvResponseDTO;
import com.smartRoute.intergrations.dto.PakEvSyncResultDTO;
import com.smartRoute.intergrations.dto.PriceDTO;
import com.smartRoute.intergrations.dto.PaymentOptionDTO;
import com.smartRoute.repository.StationRepository;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class PakEvSyncService {

    private final PakEvClient pakEvClient;
    private final StationRepository stationRepository;

    public PakEvSyncService(
            PakEvClient pakEvClient,
            StationRepository stationRepository) {

        this.pakEvClient = pakEvClient;
        this.stationRepository = stationRepository;
    }

    @Transactional
    public PakEvSyncResultDTO syncChargers() {

        // Fetch charger data from PakEV
        PakEvResponseDTO apiResponse = pakEvClient.fetchChargers();

        int inserted = 0;
        int updated = 0;

        if (apiResponse == null || apiResponse.getData() == null) {
            throw new IllegalStateException(
                    "Invalid response received from PakEV"
            );
        }

        for (PakEvChargerDTO charger : apiResponse.getData()) {

            if (charger.getId() == null || charger.getId().isBlank()) {
                continue;
            }

            // Find existing station using PakEV external ID
            var existingStation = stationRepository
                    .findByExternalId(charger.getId());


            Station station = existingStation.orElseGet(Station::new);

            boolean isNew = station.getId() == null;


            mapChargerToStation(charger, station);

            station.setLastSyncedAt(LocalDateTime.now());

            stationRepository.save(station);

            if (isNew) {
                inserted++;
            } else {
                updated++;
            }
        }

        PakEvSyncResultDTO result = new PakEvSyncResultDTO();

        result.setFetched(apiResponse.getData().size());
        result.setInserted(inserted);
        result.setUpdated(updated);

        return result;
    }


    private void mapChargerToStation(
            PakEvChargerDTO charger,
            Station station) {

        station.setExternalId(charger.getId());
        station.setName(charger.getName());
        station.setType(charger.getType());
        station.setCity(charger.getCity());
        station.setAddress(charger.getAddress());

        station.setLatitude(charger.getLat());
        station.setLongitude(charger.getLng());

        station.setPowerKw(charger.getPowerKw());
        station.setSpeed(charger.getSpeed());
        station.setStatus(charger.getStatus());

        station.setOperator(charger.getOperator());
        station.setSource(charger.getSource());

        station.setBookable(charger.getBookable());
        station.setRating(charger.getRating());
        station.setReviewCount(charger.getReviewCount());

        station.setSourceUrl(charger.getUrl());
        station.setDirectionsUrl(charger.getDirectionsUrl());

        // Normal charging price
        station.setPrice(mapPrice(charger.getPrice()));

        // Solar charging price
        station.setSolarPrice(mapPrice(charger.getSolarPrice()));

        // Operating hours
        if (charger.getHours() != null) {

            StationHours hours = new StationHours();

            hours.setOpen24h(charger.getHours().getOpen24h());
            hours.setFrom(charger.getHours().getFrom());
            hours.setTo(charger.getHours().getTo());
            hours.setText(charger.getHours().getText());

            station.setHours(hours);

        } else {
            station.setHours(null);
        }

        // Connectors
        List<String> connectors = charger.getConnectors() == null
                ? new ArrayList<>()
                : new ArrayList<>(charger.getConnectors());

        station.setConnectors(connectors);

        // Payment options
        List<StationPaymentOption> paymentOptions = new ArrayList<>();

        if (charger.getPaymentOptions() != null) {

            for (PaymentOptionDTO option : charger.getPaymentOptions()) {

                StationPaymentOption payment =
                        new StationPaymentOption();

                payment.setId(option.getId());
                payment.setLabel(option.getLabel());

                paymentOptions.add(payment);
            }
        }

        station.setPaymentOptions(paymentOptions);
    }

    private StationPrice mapPrice(PriceDTO priceDTO) {

        if (priceDTO == null) {
            return null;
        }

        StationPrice price = new StationPrice();

        price.setAmount(priceDTO.getAmount());
        price.setCurrency(priceDTO.getCurrency());
        price.setPer(priceDTO.getPer());

        return price;
    }
}
