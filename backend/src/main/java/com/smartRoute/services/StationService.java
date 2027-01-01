
package com.smartRoute.services;

import com.smartRoute.dto.StationRequestDTO;
import com.smartRoute.dto.StationResponseDTO;
import com.smartRoute.dto.StationDetailsDTO;
import com.smartRoute.entity.Station;
import com.smartRoute.entity.StationPrice;
import com.smartRoute.repository.StationRepository;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StationService {

    private final StationRepository stationRepository;

    public StationService(StationRepository stationRepository) {
        this.stationRepository = stationRepository;
    }

    // Create a station
    public StationResponseDTO createStation(StationRequestDTO request) {

        Station station = new Station();

        mapRequestToEntity(request, station);

        Station savedStation = stationRepository.save(station);

        return mapEntityToResponse(savedStation);
    }

    // Get all stations
    @Transactional(readOnly = true)
    public List<StationResponseDTO> getAllStations() {

        return stationRepository.findAll()
                .stream()
                .map(this::mapEntityToResponse)
                .toList();
    }

    // Get station by ID
    @Transactional(readOnly = true)
    public StationResponseDTO getStationById(Long id) {

        Station station = stationRepository.findById(id)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Station not found with ID: " + id
                        )
                );

        return mapEntityToResponse(station);
    }

    // Load collections only for an opened station, never for the whole map.
    @Transactional(readOnly = true)
    public StationDetailsDTO details(Long id) {
        var station = stationRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Station not found with ID: " + id));
        var hours = station.getHours();
        var price = station.getPrice();
        String schedule = hours == null ? null : hours.getText();
        if (hours != null && hours.getFrom() != null && hours.getTo() != null
                && (schedule == null || schedule.isBlank() || schedule.equalsIgnoreCase("Hours not listed"))) {
            schedule = hours.getFrom() + " – " + hours.getTo();
        }
        return new StationDetailsDTO(station.getConnectors().stream()
                .filter(label -> label != null && !label.isBlank()).toList(),
                station.getPaymentOptions().stream().filter(java.util.Objects::nonNull)
                        .map(option -> option.getLabel() != null ? option.getLabel() : option.getId())
                        .filter(label -> label != null && !label.isBlank()).toList(),
                schedule,
                hours != null && Boolean.TRUE.equals(hours.getOpen24h()),
                price == null ? null : price.getCurrency(),
                price == null ? null : price.getPer(),
                station.getLastSyncedAt());
    }

    // Update a station
    public StationResponseDTO updateStation(
            Long id,
            StationRequestDTO request) {

        Station station = stationRepository.findById(id)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Station not found with ID: " + id
                        )
                );

        mapRequestToEntity(request, station);

        Station updatedStation = stationRepository.save(station);

        return mapEntityToResponse(updatedStation);
    }

    // Delete a station
    public void deleteStation(Long id) {

        Station station = stationRepository.findById(id)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Station not found with ID: " + id
                        )
                );

        stationRepository.delete(station);
    }

    // Convert request DTO into entity
    private void mapRequestToEntity(
            StationRequestDTO request,
            Station station) {

        station.setName(request.getName());
        station.setType(request.getType());
        station.setCity(request.getCity());
        station.setAddress(request.getAddress());
        station.setLatitude(request.getLatitude());
        station.setLongitude(request.getLongitude());
        station.setPowerKw(request.getPowerKw());
        station.setSpeed(request.getSpeed());
        station.setStatus(request.getStatus());
        station.setOperator(request.getOperator());
        station.setSource(request.getSource());

        // Convert BigDecimal price into StationPrice
        if (request.getPrice() != null) {

            StationPrice price = new StationPrice();

            price.setAmount(request.getPrice());
            price.setCurrency("PKR");
            price.setPer("kWh");

            station.setPrice(price);

        } else {
            station.setPrice(null);
        }

        station.setBookable(request.getBookable());
        station.setRating(request.getRating());
        station.setReviewCount(request.getReviewCount());
        station.setSourceUrl(request.getSourceUrl());
    }

    // Convert entity into response DTO
    private StationResponseDTO mapEntityToResponse(Station station) {

        StationResponseDTO response = new StationResponseDTO();

        response.setId(station.getId());
        response.setExternalId(station.getExternalId());
        response.setName(station.getName());
        response.setType(station.getType());
        response.setCity(station.getCity());
        response.setAddress(station.getAddress());
        response.setLatitude(station.getLatitude());
        response.setLongitude(station.getLongitude());
        response.setPowerKw(station.getPowerKw());
        response.setSpeed(station.getSpeed());
        response.setStatus(station.getStatus());
        response.setOperator(station.getOperator());
        response.setSource(station.getSource());

        // Convert StationPrice into BigDecimal for response DTO
        if (station.getPrice() != null) {
            response.setPrice(station.getPrice().getAmount());
        } else {
            response.setPrice(null);
        }

        response.setBookable(station.getBookable());
        response.setRating(station.getRating());
        response.setReviewCount(station.getReviewCount());
        response.setSourceUrl(station.getSourceUrl());

        return response;
    }
}
