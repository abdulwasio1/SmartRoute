package com.smartRoute.Algorithums;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EnergyAwareDijkstraTest {

    private final EnergyAwareDijkstra algorithm =
            new EnergyAwareDijkstra();

    private final GraphNode start = new GraphNode(
            "START", 27, 68, NodeType.START, null
    );

    private final GraphNode destination = new GraphNode(
            "DESTINATION", 24, 67,
            NodeType.DESTINATION, null
    );

    private final GraphNode stationA = new GraphNode(
            "A", 26, 68,
            NodeType.CHARGING_STATION, 1L
    );

    private final GraphNode stationB = new GraphNode(
            "B", 25, 67,
            NodeType.CHARGING_STATION, 2L
    );

    private Graph createGraph() {

        Graph graph = new Graph();

        graph.addNode(start);
        graph.addNode(destination);

        return graph;
    }

    private EnergyRouteResult calculate(
            Graph graph, String percentage) {

        return algorithm.findRoute(
                graph,
                start,
                destination,
                new BigDecimal("60"),
                new BigDecimal("0.2"),
                new BigDecimal(percentage)
        );
    }

    private void assertEnergy(
            String expected, BigDecimal actual) {

        assertEquals(
                0,
                new BigDecimal(expected).compareTo(actual)
        );
    }

    @Test
    void shouldFindDirectRoute() {

        Graph graph = createGraph();

        graph.addEdge(
                start, destination, 100000, 3600
        );

        EnergyRouteResult result = calculate(graph, "50");

        assertTrue(result.journeyPossible());
        assertEquals(List.of(start, destination), result.path());
        assertTrue(result.chargingStops().isEmpty());

        assertEnergy("30", result.initialEnergyKwh());
        assertEnergy("20", result.totalConsumedEnergyKwh());
        assertEnergy("10", result.remainingEnergyKwh());
    }

    @Test
    void shouldRejectInsufficientEnergy() {

        Graph graph = createGraph();

        graph.addEdge(
                start, destination, 200000, 7200
        );

        EnergyRouteResult result = calculate(graph, "50");

        assertFalse(result.journeyPossible());
        assertTrue(result.path().isEmpty());
    }

    @Test
    void shouldFindRouteWithOneChargingStop() {

        Graph graph = createGraph();

        graph.addEdge(start, stationA, 100000, 3600);
        graph.addEdge(stationA, destination, 200000, 7200);

        EnergyRouteResult result = calculate(graph, "50");

        assertTrue(result.journeyPossible());

        assertEquals(
                List.of(start, stationA, destination),
                result.path()
        );

        assertEquals(
                List.of(stationA),
                result.chargingStops()
        );

        assertEnergy("50", result.totalChargedEnergyKwh());
        assertEnergy("60", result.totalConsumedEnergyKwh());
        assertEnergy("20", result.remainingEnergyKwh());
    }

    @Test
    void shouldSupportMultipleChargingStops() {

        Graph graph = createGraph();

        graph.addEdge(start, destination, 400000, 14000);
        graph.addEdge(start, stationA, 100000, 3600);
        graph.addEdge(stationA, stationB, 130000, 4500);
        graph.addEdge(stationB, destination, 220000, 7500);

        EnergyRouteResult result = calculate(graph, "50");

        assertTrue(result.journeyPossible());

        assertEquals(
                List.of(start, stationA, stationB, destination),
                result.path()
        );

        assertEquals(2, result.chargingStops().size());
        assertEquals(3, result.legs().size());

        assertEquals(
                450000.0,
                result.totalDistanceMeters(),
                0.001
        );

        assertEnergy("90", result.totalConsumedEnergyKwh());
        assertEnergy("76", result.totalChargedEnergyKwh());
        assertEnergy("16", result.remainingEnergyKwh());
    }

    @Test
    void shouldSelectShortestFeasibleRoute() {

        Graph graph = createGraph();

        graph.addEdge(start, stationA, 100000, 3600);
        graph.addEdge(stationA, destination, 250000, 8000);

        graph.addEdge(start, stationB, 120000, 4000);
        graph.addEdge(stationB, destination, 180000, 6000);

        EnergyRouteResult result = calculate(graph, "50");

        assertTrue(result.journeyPossible());

        assertEquals(
                List.of(start, stationB, destination),
                result.path()
        );

        assertEquals(
                300000.0,
                result.totalDistanceMeters(),
                0.001
        );
    }

    @Test
    void shouldRejectUnreachableChargingStation() {

        Graph graph = createGraph();

        graph.addEdge(start, stationA, 160000, 5000);
        graph.addEdge(stationA, destination, 100000, 3600);

        EnergyRouteResult result = calculate(graph, "50");

        assertFalse(result.journeyPossible());
    }

    @Test
    void shouldAcceptExactEnergyRequirement() {

        Graph graph = createGraph();

        graph.addEdge(start, destination, 150000, 5000);

        EnergyRouteResult result = calculate(graph, "50");

        assertTrue(result.journeyPossible());
        assertEnergy("0", result.remainingEnergyKwh());
    }

    @Test
    void shouldRejectPositiveDistanceWithZeroBattery() {

        Graph graph = createGraph();

        graph.addEdge(start, destination, 1000, 60);

        assertFalse(calculate(graph, "0").journeyPossible());
    }

    @Test
    void shouldHandleDisconnectedGraph() {

        Graph graph = createGraph();

        assertFalse(calculate(graph, "100").journeyPossible());
    }

    @Test
    void shouldRejectInvalidBatteryPercentage() {

        Graph graph = createGraph();

        assertThrows(
                IllegalArgumentException.class,
                () -> calculate(graph, "101")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> calculate(graph, "-1")
        );
    }

    @Test
    void shouldRespectDirectedEdges() {

        Graph graph = createGraph();

        graph.addEdge(destination, start, 100000, 3600);

        assertFalse(calculate(graph, "100").journeyPossible());
    }

    @Test
    void shouldMaintainEnergyBalance() {

        Graph graph = createGraph();

        graph.addEdge(start, stationA, 100000, 3600);
        graph.addEdge(stationA, destination, 200000, 7200);

        EnergyRouteResult result = calculate(graph, "50");

        assertTrue(result.journeyPossible());

        BigDecimal expectedRemaining =
                result.initialEnergyKwh()
                        .add(result.totalChargedEnergyKwh())
                        .subtract(result.totalConsumedEnergyKwh());

        assertEquals(
                0,
                expectedRemaining.compareTo(
                        result.remainingEnergyKwh()
                )
        );
    }

    @Test
    void canPreferFewerStopsWithoutChangingDefaultDistanceObjective() {
        Graph graph = createGraph();
        graph.addEdge(start, stationA, 50000, 100);
        graph.addEdge(stationA, stationB, 50000, 100);
        graph.addEdge(stationB, destination, 90000, 100);
        graph.addEdge(stationA, destination, 150000, 110);
        assertEquals(2, calculate(graph, "25").chargingStops().size());
        var fewest = algorithm.findRoute(graph, start, destination,
                new BigDecimal("60"), new BigDecimal("0.2"), new BigDecimal("25"), true);
        assertEquals(List.of(stationA), fewest.chargingStops());
        assertEquals(200000, fewest.totalDistanceMeters());
        assertEnergy("30", fewest.remainingEnergyKwh());
    }

    @Test
    void avoidsUnnecessaryChargingOnReachableDirectTrip() {
        Graph graph = createGraph();
        graph.addEdge(start, stationA, 50000, 50);
        graph.addEdge(stationA, destination, 50000, 50);
        graph.addEdge(start, destination, 105000, 120);
        var result = algorithm.findRoute(graph, start, destination,
                new BigDecimal("60"), new BigDecimal("0.2"), new BigDecimal("40"), true);
        assertEquals(List.of(start, destination), result.path());
    }
}
