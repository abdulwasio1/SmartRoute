
package com.smartRoute.services;

import com.smartRoute.Exceptions.ExternalServiceException;
import com.smartRoute.dto.osrm.OsrmRouteResponseDTO;
import com.smartRoute.dto.osrm.OsrmTableResponseDTO;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.StringJoiner;

@Service
public class OsrmService {

    static final int TABLE_LIMIT = 20;

    private final RestClient osrmRestClient;

    public OsrmService(RestClient osrmRestClient) {
        this.osrmRestClient = osrmRestClient;
    }

    public OsrmRouteResponseDTO getRoute(
            double startLongitude,
            double startLatitude,
            double destinationLongitude,
            double destinationLatitude) {

        validateCoordinates(startLongitude, startLatitude);
        validateCoordinates(destinationLongitude, destinationLatitude);

        String endpoint = "/route/v1/driving/"
                + startLongitude + "," + startLatitude
                + ";" + destinationLongitude + "," + destinationLatitude
                + "?alternatives=true&overview=full&geometries=geojson";

        OsrmRouteResponseDTO response;

        try {
            response = osrmRestClient.get()
                    .uri(endpoint)
                    .retrieve()
                    .body(OsrmRouteResponseDTO.class);

        } catch (RestClientException ex) {
            throw translateFailure(ex);
        }
        validateResponse(response);
        return response;
    }

    private RuntimeException translateFailure(RestClientException ex) {
        if (ex instanceof RestClientResponseException response && response.getStatusCode().value() == 400) {
            return new IllegalStateException("No road route was returned. Try nearby points on a drivable road.", ex);
        }
        if (ex instanceof ResourceAccessException) {

            return new ExternalServiceException(
                    "Unable to connect to the OSRM routing service. Please try again later.",
                    ex
            );
        }

        return new ExternalServiceException("Routing service unavailable. Please try again later.", ex);
    }

    private void validateResponse(OsrmRouteResponseDTO response) {
        if (response == null || !"Ok".equals(response.getCode())) {
            throw new IllegalStateException(
                    "OSRM could not calculate a valid route."
            );
        }

        if (response.getRoutes() == null || response.getRoutes().isEmpty()) {
            throw new IllegalStateException(
                    "OSRM returned no routes."
            );
        }
    }

    private void validateCoordinates(double longitude, double latitude) {

        if (!Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException(
                    "Longitude must be between -180 and 180"
            );
        }

        if (!Double.isFinite(latitude) || latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException(
                    "Latitude must be between -90 and 90"
            );
        }
    }

    public OsrmTableResponseDTO getTable(List<double[]> coordinates) {

        if (coordinates == null || coordinates.isEmpty()) {
            throw new IllegalArgumentException(
                    "Coordinates cannot be null or empty."
            );
        }

        if (coordinates.size() > TABLE_LIMIT) {
            throw new IllegalArgumentException(
                    "Maximum " + TABLE_LIMIT + " coordinates per table request."
            );
        }

        StringJoiner coordinateString = new StringJoiner(";");

        for (double[] coordinate : coordinates) {

            if (coordinate == null || coordinate.length != 2) {
                throw new IllegalArgumentException(
                        "Each coordinate must contain longitude and latitude."
                );
            }

            double longitude = coordinate[0];
            double latitude = coordinate[1];

            if (!Double.isFinite(longitude) ||
                    longitude < -180 || longitude > 180) {
                throw new IllegalArgumentException(
                        "Invalid longitude."
                );
            }

            if (!Double.isFinite(latitude) ||
                    latitude < -90 || latitude > 90) {
                throw new IllegalArgumentException(
                        "Invalid latitude."
                );
            }

            coordinateString.add(longitude + "," + latitude);
        }

        String endpoint = "/table/v1/driving/"
                + coordinateString
                + "?annotations=distance,duration";

        try {

            OsrmTableResponseDTO response = osrmRestClient.get()
                    .uri(endpoint)
                    .retrieve()
                    .body(OsrmTableResponseDTO.class);

            if (response == null ||
                    !"Ok".equals(response.getCode()) ||
                    response.getDistances() == null ||
                    response.getDurations() == null) {

                throw new IllegalStateException(
                        "OSRM could not generate a valid distance table."
                );
            }

            return response;

        } catch (RestClientException ex) {
            throw translateFailure(ex);
        }
    }

}