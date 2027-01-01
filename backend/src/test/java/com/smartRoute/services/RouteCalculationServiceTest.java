package com.smartRoute.services;

import com.smartRoute.Algorithums.EnergyAwareDijkstra;
import com.smartRoute.Algorithums.Graph;
import com.smartRoute.Algorithums.GraphNode;
import com.smartRoute.Algorithums.NodeType;
import com.smartRoute.dto.osrm.OsrmGeometryDTO;
import com.smartRoute.dto.osrm.OsrmRouteDTO;
import com.smartRoute.dto.osrm.OsrmRouteResponseDTO;
import com.smartRoute.dto.route.RouteCalculationRequestDTO;
import com.smartRoute.dto.route.RoutePointDTO;
import com.smartRoute.dto.route.RouteStatus;
import com.smartRoute.entity.Station;
import com.smartRoute.entity.vehicle;
import com.smartRoute.entity.vehicleType;
import com.smartRoute.repository.StationRepository;
import com.smartRoute.repository.vehicleRepo;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RouteCalculationServiceTest {
    private final vehicleRepo vehicles = mock(vehicleRepo.class);
    private final StationRepository stations = mock(StationRepository.class);
    private final EvGraphService graphs = mock(EvGraphService.class);
    private final OsrmService roads = mock(OsrmService.class);
    private final RouteCalculationService service = new RouteCalculationService(
            vehicles, stations, new EnergyAwareRoutingService(vehicles, graphs, new EnergyAwareDijkstra()), roads);

    private final GraphNode start = new GraphNode("START", 27.7052, 68.8574, NodeType.START, null);
    private final GraphNode charger = new GraphNode("CHARGER_153", 26.654305, 67.999843,
            NodeType.CHARGING_STATION, 153L);
    private final GraphNode end = new GraphNode("DESTINATION", 24.8607, 67.0011, NodeType.DESTINATION, null);

    private RouteCalculationRequestDTO request(int level) {
        return new RouteCalculationRequestDTO(6, BigDecimal.valueOf(level),
                BigDecimal.valueOf(start.getLatitude()), BigDecimal.valueOf(start.getLongitude()),
                BigDecimal.valueOf(end.getLatitude()), BigDecimal.valueOf(end.getLongitude()),
                BigDecimal.TEN, true);
    }

    private void electric(Graph graph) {
        var car = new vehicle();
        car.setId(6);
        car.setType(vehicleType.EV);
        car.setBatteryCapacityKwh(new BigDecimal("69.90"));
        car.setEnergyConsumptionKwhPerKm(new BigDecimal("0.177"));
        when(vehicles.findById(6)).thenReturn(Optional.of(car));
        when(graphs.buildEvGraph(27.7052, 68.8574, 24.8607, 67.0011, 10))
                .thenReturn(new EvGraphService.Result(graph, start, end, 1, 1));
    }

    private void road(GraphNode a, GraphNode b, Number meters) {
        var geo = new OsrmGeometryDTO();
        geo.setCoordinates(List.of(List.of(a.getLongitude(), a.getLatitude()),
                List.of(b.getLongitude(), b.getLatitude())));
        var route = new OsrmRouteDTO();
        route.setDistance(meters);
        route.setDuration(600);
        route.setGeometry(geo);
        var response = new OsrmRouteResponseDTO();
        response.setCode("Ok");
        response.setRoutes(List.of(route));
        when(roads.getRoute(a.getLongitude(), a.getLatitude(), b.getLongitude(), b.getLatitude()))
                .thenReturn(response);
    }

    @Test
    void sumsFinalRoadDistancesAndJoinsTheGeometryAtTheCharger() {
        var graph = new Graph();
        graph.addEdge(start, charger, 158490, 600);
        graph.addEdge(charger, end, 321341, 600);
        electric(graph);
        var stop = new Station();
        stop.setId(153L);
        stop.setName("New Ali Trucking Station");
        stop.setLatitude(charger.getLatitude());
        stop.setLongitude(charger.getLongitude());
        when(stations.findById(153L)).thenReturn(Optional.of(stop));
        road(start, charger, 158489.8);
        road(charger, end, 321340.9);

        var response = service.calculateRoute(request(60));
        assertTrue(response.journeyPossible());
        assertEquals(479.8307, response.totalDistanceKm());
        assertEquals(2, response.legs().size());
        assertEquals(3, response.geometry().size());
        assertEquals(new RoutePointDTO(26.654305, 67.999843), response.geometry().get(1));
        assertEquals(1, response.chargingStops().size());
        assertEquals(new BigDecimal("56.01"), response.totalReplenishedEnergy());
        assertEquals(new BigDecimal("13.02"), response.remainingEnergy());
        verify(vehicles, times(1)).findById(6);
    }

    @Test
    void rejectsLegIfTheFinalRouteExceedsTheBatteryDespiteTheTableEstimate() {
        var graph = new Graph();
        graph.addEdge(start, end, 236949, 600);
        electric(graph);
        // At 60%, range is 236949.15... m. Do not round it up to 236950 m.
        road(start, end, 236950);
        var response = service.calculateRoute(request(60));
        assertEquals(RouteStatus.NO_FEASIBLE_ROUTE_FOUND, response.status());
        assertFalse(response.journeyPossible());
        assertTrue(response.legs().isEmpty());
        assertTrue(response.geometry().isEmpty());
        assertNull(response.remainingEnergy());
        assertTrue(response.warnings().stream().anyMatch(w -> w.contains("graph distance")));
    }

    @Test
    void missingRoadDistanceCannotBecomeAFreeLeg() {
        var graph = new Graph();
        graph.addEdge(start, end, 150000, 600);
        electric(graph);
        road(start, end, null);
        assertThrows(IllegalStateException.class, () -> service.calculateRoute(request(60)));
    }

    @Test
    void petrolCanShowTheDriveWhenThereIsTooLittleFuel() {
        var car = new vehicle();
        car.setType(vehicleType.PETROL);
        car.setFuelTankCapacityLitres(BigDecimal.valueOf(50));
        car.setFuelConsumptionKmPerLitres(BigDecimal.valueOf(12));
        when(vehicles.findById(6)).thenReturn(Optional.of(car));
        road(start, end, 480962.6);
        var response = service.calculateRoute(request(60));
        assertEquals(RouteStatus.INSUFFICIENT_FUEL, response.status());
        assertEquals(480.9626, response.totalDistanceKm());
        assertEquals(new BigDecimal("40.08"), response.totalConsumedEnergy());
        assertFalse(response.geometry().isEmpty());
        assertTrue(response.chargingStops().isEmpty());
        assertNull(response.remainingEnergy());
        verifyNoInteractions(graphs, stations);
    }
}
