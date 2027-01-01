package com.smartRoute.services;

import com.smartRoute.dto.osrm.OsrmGeometryDTO;
import com.smartRoute.entity.Station;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StationFilteringServiceTest {

    private final StationFilteringService service =
            new StationFilteringService();

    // Sample route approximately 111 km long.
    // OSRM follows [longitude, latitude] order.

    private final OsrmGeometryDTO route = geometry(List.of(
            List.of(68.0, 27.0),
            List.of(68.0, 28.0)
    ));

    // Helper method to create a temporary station
    private Station station(Double latitude, Double longitude) {

        Station station = new Station();

        station.setLatitude(latitude);
        station.setLongitude(longitude);

        return station;
    }

    // Helper method to create temporary OSRM geometry
    private OsrmGeometryDTO geometry(
            List<List<Double>> coordinates) {

        OsrmGeometryDTO geometry = new OsrmGeometryDTO();

        geometry.setType("LineString");
        geometry.setCoordinates(coordinates);

        return geometry;
    }

    // Test 1 - Station exactly on the route
    @Test
    void shouldIncludeStationOnRoute() {

        Station onRoute = station(27.5, 68.0);

        assertEquals(
                List.of(onRoute),
                service.filterStations(
                        List.of(onRoute), route, 1.0
                )
        );
    }

    // Test 2 - Station inside selected radius
    @Test
    void shouldIncludeStationInsideRadius() {

        // Approximately 3 km away
        Station near = station(27.5, 68.03);

        assertEquals(
                List.of(near),
                service.filterStations(
                        List.of(near), route, 5.0
                )
        );
    }

    // Test 3 - Station outside selected radius
    @Test
    void shouldExcludeStationOutsideRadius() {

        // Approximately 15 km away
        Station far = station(27.5, 68.15);

        assertTrue(
                service.filterStations(
                        List.of(far), route, 10.0
                ).isEmpty()
        );
    }

    // Test 4 - Station near the middle of a segment
    @Test
    void shouldCheckSegmentInteriorEvenWhenBothEndpointsAreFar() {

        // Approximately 0.5 km from route
        // More than 55 km from both endpoints

        Station middle = station(27.5, 67.995);

        assertEquals(
                List.of(middle),
                service.filterStations(
                        List.of(middle), route, 1.0
                )
        );
    }

    // Test 5 - Station before starting point
    @Test
    void shouldMeasureFromStartForStationsBeforeRoute() {

        Station near = station(26.98, 68.0);
        Station far = station(26.90, 68.0);

        assertEquals(
                List.of(near),
                service.filterStations(
                        List.of(near, far), route, 5.0
                )
        );
    }

    // Test 6 - Station beyond destination
    @Test
    void shouldMeasureFromEndForStationsBeyondDestination() {

        Station near = station(28.02, 68.0);
        Station far = station(28.10, 68.0);

        assertEquals(
                List.of(near),
                service.filterStations(
                        List.of(far, near), route, 5.0
                )
        );
    }

    // Test 7 - Dynamic user-defined radius
    @Test
    void shouldUseRadiusFromEachCall() {

        // Approximately 6.9 km away
        Station charger = station(27.5, 68.07);

        List<Station> stations = List.of(charger);

        // User selects 5 km
        assertTrue(
                service.filterStations(
                        stations, route, 5.0
                ).isEmpty()
        );

        // User selects 7.5 km
        assertEquals(
                stations,
                service.filterStations(
                        stations, route, 7.5
                )
        );

        // Another user selects 5 km
        assertTrue(
                service.filterStations(
                        stations, route, 5.0
                ).isEmpty()
        );
    }

    // Test 8 - Minimum and maximum allowed radius
    @Test
    void shouldAcceptMinimumAndMaximumRadius() {

        List<Station> stations =
                List.of(station(27.5, 68.0));

        assertEquals(
                stations,
                service.filterStations(
                        stations, route, 1.0
                )
        );

        assertEquals(
                stations,
                service.filterStations(
                        stations, route, 30.0
                )
        );
    }

    // Test 9 - Invalid radius values
    @Test
    void shouldRejectInvalidRadius() {

        double[] invalid = {
                -1.0,
                0.0,
                0.99,
                30.01,
                Double.NaN,
                Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY
        };

        for (double radius : invalid) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> service.filterStations(
                            List.of(), route, radius
                    ),
                    "Expected rejection for radius " + radius
            );
        }
    }

    // Test 10 - Ignore invalid station coordinates
    @Test
    void shouldSkipInvalidStationsAndKeepValidOnes() {

        Station valid = station(27.5, 68.0);

        List<Station> stations = Arrays.asList(
                null,
                station(null, 68.0),
                station(27.5, null),
                station(91.0, 68.0),
                station(27.5, 428.0),
                station(Double.NaN, 68.0),
                station(27.5, Double.POSITIVE_INFINITY),
                valid
        );

        assertEquals(
                List.of(valid),
                service.filterStations(
                        stations, route, 5.0
                )
        );
    }

    // Test 11 - Empty station list
    @Test
    void shouldReturnEmptyListWhenNoStationsExist() {

        assertTrue(
                service.filterStations(
                        List.of(), route, 10.0
                ).isEmpty()
        );
    }

    // Test 12 - Null station list
    @Test
    void shouldRejectNullStationList() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.filterStations(
                        null, route, 10.0
                )
        );
    }

    // Test 13 - Duplicate GPS coordinates
    @Test
    void shouldHandleRepeatedPointsWithoutDuplicatingStation() {

        OsrmGeometryDTO repeated = geometry(List.of(
                List.of(68.0, 27.0),
                List.of(68.0, 27.0),
                List.of(68.0, 28.0)
        ));

        Station start = station(27.0, 68.0);
        Station middle = station(27.5, 68.0);

        List<Station> stations = List.of(start, middle);

        assertEquals(
                stations,
                service.filterStations(
                        stations, repeated, 1.0
                )
        );
    }

    // Test 14 - Route containing a turn
    @Test
    void shouldFindStationNearSecondSegmentAfterTurn() {

        OsrmGeometryDTO turn = geometry(List.of(
                List.of(68.0, 27.0),
                List.of(68.0, 28.0),
                List.of(69.0, 28.0)
        ));

        Station afterTurn = station(28.0, 68.5);
        Station offRoute = station(27.5, 68.5);

        assertEquals(
                List.of(afterTurn),
                service.filterStations(
                        List.of(offRoute, afterTurn),
                        turn,
                        1.0
                )
        );
    }

    // Test 15 - Missing or incomplete route geometry
    @Test
    void shouldRejectMissingOrIncompleteGeometry() {

        assertInvalidGeometry(null);

        assertInvalidGeometry(geometry(null));

        assertInvalidGeometry(geometry(List.of()));

        assertInvalidGeometry(
                geometry(List.of(
                        List.of(68.0, 27.0)
                ))
        );
    }

    // Test 16 - Invalid coordinates received from OSRM
    @Test
    void shouldRejectInvalidRouteCoordinates() {

        List<Double> start = List.of(68.0, 27.0);

        List<List<Double>> invalidPoints = Arrays.asList(
                null,
                List.of(68.0),
                Arrays.asList(null, 27.0),
                Arrays.asList(68.0, null),
                List.of(181.0, 27.0),
                List.of(68.0, -91.0),
                List.of(Double.NaN, 27.0),
                List.of(68.0, Double.POSITIVE_INFINITY)
        );

        for (List<Double> point : invalidPoints) {

            assertInvalidGeometry(
                    geometry(Arrays.asList(start, point))
            );
        }
    }

    // Helper method for invalid geometry testing
    private void assertInvalidGeometry(
            OsrmGeometryDTO invalid) {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.filterStations(
                        List.of(), invalid, 10.0
                )
        );
    }
}