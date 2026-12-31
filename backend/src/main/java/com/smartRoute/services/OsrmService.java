
package com.smartRoute.services;

import com.smartRoute.Exceptions.ExternalServiceException;
import com.smartRoute.dto.osrm.OsrmRouteResponseDTO;
import com.smartRoute.dto.osrm.OsrmTableResponseDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.StringJoiner;

@Service
public class OsrmService {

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

        } catch (ResourceAccessException ex) {

            throw new ExternalServiceException(
                    "Unable to connect to the OSRM routing service. Please try again later.",
                    ex
            );
        }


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

        return response;
    }

    private void validateCoordinates(double longitude, double latitude) {

        if (longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException(
                    "Longitude must be between -180 and 180"
            );
        }

        if (latitude < -90 || latitude > 90) {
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

        if (coordinates.size() > 20) {
            throw new IllegalArgumentException(
                    "Maximum 20 coordinates are allowed."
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

        } catch (org.springframework.web.client.ResourceAccessException ex) {

            throw new com.smartRoute.Exceptions.ExternalServiceException(
                    "Unable to connect to OSRM Table service.",
                    ex
            );
        }
    }

}
