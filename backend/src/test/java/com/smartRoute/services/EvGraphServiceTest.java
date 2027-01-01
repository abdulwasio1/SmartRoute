package com.smartRoute.services;

import com.smartRoute.Algorithums.GraphNode;
import com.smartRoute.Algorithums.NodeType;
import com.smartRoute.Exceptions.ExternalServiceException;
import com.smartRoute.dto.osrm.OsrmGeometryDTO;
import com.smartRoute.dto.osrm.OsrmRouteDTO;
import com.smartRoute.dto.osrm.OsrmRouteResponseDTO;
import com.smartRoute.dto.osrm.OsrmTableResponseDTO;
import com.smartRoute.entity.Station;
import com.smartRoute.repository.StationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class EvGraphServiceTest {

    private final StationRepository repository = mock(StationRepository.class);
    private final OsrmService osrm = mock(OsrmService.class);
    private final EvGraphService service = createService(osrm);

    private EvGraphService createService(OsrmService client) {
        return new EvGraphService(client, repository, new StationFilteringService(),
                new GraphBuilderService(client));
    }

    private Station station(long id, double lat, double lon) {
        Station station = new Station();
        station.setId(id);
        station.setType("public");
        station.setStatus("unknown");
        station.setLatitude(lat);
        station.setLongitude(lon);
        return station;
    }

    private OsrmRouteResponseDTO route(List<List<Double>> coordinates) {
        OsrmGeometryDTO geometry = new OsrmGeometryDTO();
        geometry.setType("LineString");
        geometry.setCoordinates(coordinates);
        OsrmRouteDTO route = new OsrmRouteDTO();
        route.setGeometry(geometry);
        OsrmRouteResponseDTO response = new OsrmRouteResponseDTO();
        response.setCode("Ok");
        response.setRoutes(List.of(route));
        return response;
    }

    private void prepareRoute() {
        when(osrm.getRoute(68, 27, 68, 28))
                .thenReturn(route(List.of(List.of(68.0, 27.0), List.of(68.0, 28.0))));
        when(osrm.getTable(anyList())).thenAnswer(call -> {
            List<double[]> points = call.getArgument(0);
            int n = points.size();
            assertTrue(n >= 2 && n <= 20);
            for (var point : points) {
                assertTrue(point[0] >= 68.0 && point[0] <= 68.12);
                assertTrue(point[1] >= 27.0 && point[1] <= 28.0);
            }
            List<List<Double>> matrix = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                List<Double> row = new ArrayList<>(Collections.nCopies(n, 100.0));
                row.set(i, 0.0);
                matrix.add(row);
            }
            OsrmTableResponseDTO response = new OsrmTableResponseDTO();
            response.setCode("Ok");
            response.setDistances(matrix);
            response.setDurations(matrix);
            return response;
        });
    }

    private List<Long> ids(EvGraphService.Result result) {
        return result.graph().getNodes().stream()
                .filter(node -> node.getType() == NodeType.CHARGING_STATION)
                .map(GraphNode::getStationId).toList();
    }

    @Test
    void shouldBuildDirectedGraphFromRouteAndTableJson() {
        // Exercise the real OSRM client and JSON mapping without contacting a live server.
        RestClient.Builder client = RestClient.builder().baseUrl("https://osrm.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(client).build();
        server.expect(requestTo("https://osrm.test/route/v1/driving/68.0,27.0;69.0,28.0"
                        + "?alternatives=true&overview=full&geometries=geojson"))
                .andRespond(withSuccess("""
                        {"code":"Ok","routes":[{"distance":210000,"duration":8400,
                        "geometry":{"type":"LineString","coordinates":[[68,27],[68,28],[69,28]]}}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://osrm.test/table/v1/driving/68.0,27.0;68.5,28.0;69.0,28.0"
                        + "?annotations=distance,duration"))
                .andRespond(withSuccess("""
                        {"code":"Ok","distances":[[0,156000,null],[157500,0,54000],[null,55000,0]],
                         "durations":[[0,6900,null],[7000,0,1800],[null,1900,0]]}
                        """, MediaType.APPLICATION_JSON));
        when(repository.findAll()).thenReturn(List.of(
                station(2, 27.5, 68.5), station(8, 28, 68.5)));

        var result = createService(new OsrmService(client.build()))
                .buildEvGraph(27, 68, 28, 69, 1);

        assertEquals(List.of(8L), ids(result));
        assertEquals(NodeType.START, result.start().getType());
        assertEquals(NodeType.DESTINATION, result.destination().getType());
        var edges = result.graph().getEdges(result.start());
        assertEquals(1, edges.size());
        assertEquals("CHARGER_8", edges.getFirst().getDestination().getId());
        assertEquals(156000, edges.getFirst().getDistanceMeters());
        assertEquals(6900, edges.getFirst().getDurationSeconds());
        var reverse = result.graph().getEdges(edges.getFirst().getDestination()).stream()
                .filter(edge -> edge.getDestination().equals(result.start())).findFirst().orElseThrow();
        assertEquals(157500, reverse.getDistanceMeters());
        assertEquals(7000, reverse.getDurationSeconds());
        assertEquals(1, result.graph().getEdges(result.destination()).size());
        verify(repository).findAll();
        server.verify();
    }

    @Test
    void shouldUsePerRequestRadiusAndDefaultToTenKm() {
        prepareRoute();
        when(repository.findAll()).thenReturn(List.of(
                station(5, 27.5, 68.07), station(6, 27.7, 68.12)));
        assertEquals(List.of(), ids(service.buildEvGraph(27, 68, 28, 68, 5)));
        assertEquals(List.of(5L, 6L), ids(service.buildEvGraph(27, 68, 28, 68, 12.5)));
        assertEquals(List.of(5L), ids(service.buildEvGraph(27, 68, 28, 68)));
    }

    @Test
    void shouldAllowDirectGraphWithoutChargingStations() {
        prepareRoute();
        when(repository.findAll()).thenReturn(List.of());
        var result = service.buildEvGraph(27, 68, 28, 68);
        assertEquals(2, result.graph().getNodes().size());
        assertEquals(0, result.candidateCount());
        assertFalse(result.selectionLimited());
        assertEquals(result.destination(), result.graph().getEdges(result.start()).getFirst().getDestination());
        verify(osrm).getTable(anyList());
    }

    @Test
    void shouldKeepUnknownPublicStationsButExcludeNonPublicAndUnavailableOnes() {
        prepareRoute();
        Station home = station(1, 27.1, 68);
        home.setType("home");
        Station business = station(2, 27.2, 68);
        business.setType("business");
        Station offline = station(3, 27.3, 68);
        offline.setStatus("OUT OF SERVICE");
        Station valid = station(4, 27.4, 68);
        valid.setType(" Public ");
        Station invalid = station(5, 27.5, 68);
        invalid.setLatitude(null);
        Station unsaved = station(6, 27.6, 68);
        unsaved.setId(null);
        Station missingStatus = station(7, 27.7, 68);
        missingStatus.setStatus(null);
        when(repository.findAll()).thenReturn(Arrays.asList(
                null, home, business, offline, valid, invalid, unsaved, missingStatus));

        var result = service.buildEvGraph(27, 68, 28, 68);
        assertEquals(List.of(4L, 7L), ids(result));
        assertEquals(2, result.candidateCount());
    }

    @Test
    void shouldKeepAllEighteenStationsInTravelOrder() {
        prepareRoute();
        List<Station> stations = new ArrayList<>();
        for (int i = 18; i >= 1; i--) {
            stations.add(station(i, 27 + i * 0.05, 68));
        }
        when(repository.findAll()).thenReturn(stations);
        var result = service.buildEvGraph(27, 68, 28, 68);
        assertEquals(20, result.graph().getNodes().size());
        assertFalse(result.selectionLimited());
        assertEquals(18, result.selectedCount());
        assertEquals(stations.reversed().stream().map(Station::getId).toList(), ids(result));
    }

    @Test
    void shouldIncludeAllMatchesRegardlessOfRepositoryOrder() {
        prepareRoute();
        List<Station> stations = new ArrayList<>();
        for (int i = 1; i <= 30; i++) {
            stations.add(station(i, 27 + i * 0.001, 68));
        }
        stations.add(station(31, 27.35, 68));
        stations.add(station(32, 27.75, 68));
        when(repository.findAll()).thenReturn(stations, stations.reversed());

        var first = service.buildEvGraph(27, 68, 28, 68);
        var second = service.buildEvGraph(27, 68, 28, 68);
        assertFalse(first.selectionLimited());
        assertEquals(32, first.candidateCount());
        assertEquals(32, first.selectedCount());
        assertEquals(34, first.graph().getNodes().size());
        assertTrue(ids(first).containsAll(List.of(31L, 32L)));
        assertEquals(ids(first), ids(second));
        verify(osrm, times(12)).getTable(anyList());
        verify(osrm, times(2)).getRoute(68, 27, 68, 28);
        verifyNoMoreInteractions(osrm);
    }

    @Test
    void shouldUsePowerThenDatabaseIdToBreakTiesAtOneSite() {
        prepareRoute();
        List<Station> stations = new ArrayList<>();
        for (int i = 20; i >= 1; i--) {
            stations.add(station(i, 27.5, 68));
        }
        stations.getFirst().setPowerKw(BigDecimal.valueOf(150));
        when(repository.findAll()).thenReturn(stations);
        var result = service.buildEvGraph(27, 68, 28, 68);
        assertEquals(20, ids(result).size());
        assertEquals(20L, ids(result).getFirst());
        assertTrue(ids(result).contains(20L));
        assertTrue(ids(result).contains(17L));
        assertTrue(ids(result).contains(18L));
        assertTrue(ids(result).contains(19L));
    }

    @Test
    void shouldValidateBeforeNetworkAndDatabaseAccess() {
        assertThrows(IllegalArgumentException.class, () -> service.buildEvGraph(27, 68, 28, 68, 0));
        assertThrows(IllegalArgumentException.class, () -> service.buildEvGraph(27, 68, 28, 68, 31));
        assertThrows(IllegalArgumentException.class, () -> service.buildEvGraph(27, 68, 28, 68, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> service.buildEvGraph(91, 68, 28, 68));
        assertThrows(IllegalArgumentException.class, () -> service.buildEvGraph(27, 68, 28, Double.NaN));
        verifyNoInteractions(osrm, repository);
    }

    @Test
    void shouldStopBeforeTableWhenGeometryIsInvalid() {
        when(osrm.getRoute(68, 27, 68, 28)).thenReturn(
                route(List.of(List.of(68.0, 27.0), List.of(68.0, 180.0))));
        assertThrows(IllegalStateException.class, () -> service.buildEvGraph(27, 68, 28, 68));
        verify(osrm, never()).getTable(anyList());
    }

    @Test
    void shouldStopWhenOsrmReturnsNoRoute() {
        when(osrm.getRoute(68, 27, 68, 28)).thenReturn(new OsrmRouteResponseDTO());
        assertThrows(IllegalStateException.class, () -> service.buildEvGraph(27, 68, 28, 68));
        verifyNoInteractions(repository);
        verify(osrm, never()).getTable(anyList());
    }

    @Test
    void shouldPropagateTableFailureWithoutInventingEdges() {
        when(osrm.getRoute(68, 27, 68, 28))
                .thenReturn(route(List.of(List.of(68.0, 27.0), List.of(68.0, 28.0))));
        when(osrm.getTable(anyList())).thenThrow(new ExternalServiceException("timeout", null));
        assertThrows(ExternalServiceException.class, () -> service.buildEvGraph(27, 68, 28, 68));
    }

    @Test
    void manualStopsForcePrefixWithoutDiscardingOtherSites() {
        prepareRoute();
        List<Station> all = new ArrayList<>();
        for (long i=1; i<=25; i++) all.add(station(i,27.5,68));
        when(repository.findAll()).thenReturn(all);
        var r = service.buildEvGraph(27,68,28,68,10,List.of(25L,21L));
        assertEquals(27,r.graph().getNodes().size());
        var first = r.graph().getEdges(r.start());
        assertEquals(1,first.size());
        assertEquals(25L,first.getFirst().getDestination().getStationId());
        var next = r.graph().getEdges(first.getFirst().getDestination());
        assertEquals(1,next.size());
        assertEquals(21L,next.getFirst().getDestination().getStationId());
        assertTrue(r.graph().getEdges(next.getFirst().getDestination()).stream()
                .anyMatch(e -> e.getDestination().equals(r.destination())));
        assertThrows(IllegalArgumentException.class, () ->
                service.buildEvGraph(27,68,28,68,10,List.of(25L,25L)));
    }

    @Test
    void includesAllFortyFourMatchingStationsAndBothEndpoints() {
        prepareRoute();
        List<Station> all = new ArrayList<>();
        for (int i = 1; i <= 44; i++) all.add(station(i, 27 + i * 0.02, 68));
        when(repository.findAll()).thenReturn(all);
        var result = service.buildEvGraph(27, 68, 28, 68);
        assertEquals(44, result.candidateCount());
        assertEquals(44, result.selectedCount());
        assertFalse(result.selectionLimited());
        assertEquals(46, result.graph().getNodes().size());
        for (var node : result.graph().getNodes()) {
            assertEquals(45, result.graph().getEdges(node).size());
        }
        verify(osrm, times(10)).getTable(anyList());
    }
}