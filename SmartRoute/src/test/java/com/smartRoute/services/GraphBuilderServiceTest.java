
package com.smartRoute.services;

import com.smartRoute.Algorithums.Graph;
import com.smartRoute.Algorithums.GraphNode;
import com.smartRoute.Algorithums.NodeType;
import com.smartRoute.entity.Station;
import com.smartRoute.dto.osrm.OsrmRouteDTO;
import com.smartRoute.dto.osrm.OsrmRouteResponseDTO;

import com.smartRoute.dto.osrm.OsrmTableResponseDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GraphBuilderServiceTest {

    @Mock
    private OsrmService osrmService;

    @InjectMocks
    private GraphBuilderService graphBuilderService;

    @Test
    void shouldConnectNodesUsingOsrmData() {

        Graph graph = new Graph();

        GraphNode start = new GraphNode(
                "START",
                27.35,
                68.52,
                NodeType.START,
                null
        );

        GraphNode charger = new GraphNode(
                "CHARGER_1",
                27.36,
                68.53,
                NodeType.CHARGING_STATION,
                1L
        );

        OsrmRouteDTO route = new OsrmRouteDTO();
        route.setDistance(25000);
        route.setDuration(1800);

        OsrmRouteResponseDTO response =
                new OsrmRouteResponseDTO();

        response.setRoutes(List.of(route));

        when(osrmService.getRoute(
                68.52, 27.35, 68.53, 27.36
        )).thenReturn(response);

        graphBuilderService.connectNodes(
                graph, start, charger
        );

        assertEquals(1, graph.getEdges(start).size());

        assertEquals(
                25000,
                graph.getEdges(start).get(0).getDistanceMeters()
        );

        assertEquals(
                1800,
                graph.getEdges(start).get(0).getDurationSeconds()
        );

        assertEquals(
                charger,
                graph.getEdges(start).get(0).getDestination()
        );

        verify(osrmService, times(1)).getRoute(
                68.52, 27.35, 68.53, 27.36
        );
    }

    @Test
    void shouldRejectNullGraph() {

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode destination = new GraphNode(
                "DESTINATION", 27.36, 68.53,
                NodeType.DESTINATION, null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> graphBuilderService.connectNodes(
                        null, start, destination
                )
        );

        verifyNoInteractions(osrmService);
    }

    @Test
    void shouldRejectNullNodes() {

        Graph graph = new Graph();

        assertThrows(
                IllegalArgumentException.class,
                () -> graphBuilderService.connectNodes(
                        graph, null, null
                )
        );

        verifyNoInteractions(osrmService);
    }



    @Test
    void shouldBuildCompleteDirectedGraph() {

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode charger = new GraphNode(
                "CHARGER_1", 27.36, 68.53,
                NodeType.CHARGING_STATION, 1L
        );

        GraphNode destination = new GraphNode(
                "DESTINATION", 27.37, 68.54,
                NodeType.DESTINATION, null
        );

        OsrmTableResponseDTO response = new OsrmTableResponseDTO();

        response.setDistances(List.of(
                List.of(0.0, 10000.0, 20000.0),
                List.of(11000.0, 0.0, 9000.0),
                List.of(21000.0, 9500.0, 0.0)
        ));

        response.setDurations(List.of(
                List.of(0.0, 600.0, 1200.0),
                List.of(660.0, 0.0, 540.0),
                List.of(1260.0, 570.0, 0.0)
        ));

        when(osrmService.getTable(anyList()))
                .thenReturn(response);

        Graph graph = graphBuilderService.buildGraph(
                List.of(start, charger, destination)
        );

        assertEquals(3, graph.getNodes().size());

        assertEquals(2, graph.getEdges(start).size());
        assertEquals(2, graph.getEdges(charger).size());
        assertEquals(2, graph.getEdges(destination).size());

        verify(osrmService, times(1)).getTable(anyList());
    }



    @Test
    void shouldRejectEmptyNodeList() {

        assertThrows(
                IllegalArgumentException.class,
                () -> graphBuilderService.buildGraph(List.of())
        );

        verifyNoInteractions(osrmService);
    }

    @Test
    void shouldRejectNullNodeList() {

        assertThrows(
                IllegalArgumentException.class,
                () -> graphBuilderService.buildGraph(null)
        );

        verifyNoInteractions(osrmService);
    }

    @Test
    void shouldRejectDuplicateNodeIds() {

        GraphNode first = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode second = new GraphNode(
                "START", 27.36, 68.53,
                NodeType.DESTINATION, null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> graphBuilderService.buildGraph(
                        List.of(first, second)
                )
        );

        verifyNoInteractions(osrmService);
    }

    @Test
    void preservesEveryDirectedPairAcrossBatches() {
        when(osrmService.getTable(anyList())).thenAnswer(call -> {
            List<double[]> points = call.getArgument(0);
            assertTrue(points.size() <= 20);
            var matrix = points.stream().map(from -> points.stream()
                    .map(to -> from[0] * 100 + to[0]).toList()).toList();
            var response = new OsrmTableResponseDTO();
            response.setDistances(matrix);
            response.setDurations(matrix);
            return response;
        });
        for (int size : new int[]{20, 21, 30, 31, 46, 51}) {
            var nodes = batchNodes(size);
            var graph = graphBuilderService.buildGraph(nodes);
            for (var source : nodes) {
                assertEquals(size - 1, graph.getEdges(source).size());
                for (var edge : graph.getEdges(source)) {
                    assertNotEquals(source, edge.getDestination());
                    assertEquals(source.getLongitude() * 100 + edge.getDestination().getLongitude(),
                            edge.getDistanceMeters());
                }
            }
        }
    }

    private List<GraphNode> batchNodes(int size) {
        return java.util.stream.IntStream.range(0, size).mapToObj(i ->
                new GraphNode("N" + i, 27, i, i == 0 ? NodeType.START :
                        i == size - 1 ? NodeType.DESTINATION : NodeType.CHARGING_STATION,
                        i == 0 || i == size - 1 ? null : (long) i)).toList();
    }

    @Test
    void routeCanDependOnAChargerBeyondTheOldLimit() {
        var nodes = batchNodes(46);
        when(osrmService.getTable(anyList())).thenAnswer(call -> {
            List<double[]> points = call.getArgument(0);
            var matrix = points.stream().map(from -> points.stream().map(to -> {
                if (from[0] == to[0]) return 0.0;
                if ((from[0] == 0 && to[0] == 39) || (from[0] == 39 && to[0] == 45))
                    return 100000.0;
                return null;
            }).toList()).toList();
            var response = new OsrmTableResponseDTO();
            response.setDistances(matrix);
            response.setDurations(matrix);
            return response;
        });
        var graph = graphBuilderService.buildGraph(nodes);
        assertTrue(graph.getEdges(nodes.getLast()).isEmpty());
        for (boolean fewest : new boolean[]{true, false}) {
            var result = new com.smartRoute.Algorithums.EnergyAwareDijkstra().findRoute(
                    graph, nodes.getFirst(), nodes.getLast(), new java.math.BigDecimal("18.5"),
                    new java.math.BigDecimal("0.131"), java.math.BigDecimal.valueOf(100), fewest);
            assertTrue(result.journeyPossible());
            assertEquals(List.of(nodes.get(39)), result.chargingStops());
        }
    }

    @Test
    void malformedSecondBatchAbortsPlanning() {
        var response = new OsrmTableResponseDTO();
        var matrix = java.util.Collections.nCopies(20, java.util.Collections.nCopies(20, 0.0));
        response.setDistances(matrix);
        response.setDurations(matrix);
        when(osrmService.getTable(anyList())).thenReturn(response).thenReturn(null);
        assertThrows(IllegalStateException.class, () -> graphBuilderService.buildGraph(batchNodes(46)));
        verify(osrmService, times(2)).getTable(anyList());
    }

    @Test
    void shouldRejectInvalidCoordinatesBeforeOsrmCall() {

        GraphNode invalidNode = new GraphNode(
                "START",
                Double.NaN,
                68.52,
                NodeType.START,
                null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> graphBuilderService.buildGraph(
                        List.of(invalidNode)
                )
        );

        verifyNoInteractions(osrmService);
    }

    @Test
    void shouldSkipUnreachableConnections() {

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode charger = new GraphNode(
                "CHARGER_1", 27.36, 68.53,
                NodeType.CHARGING_STATION, 1L
        );

        GraphNode destination = new GraphNode(
                "DESTINATION", 27.37, 68.54,
                NodeType.DESTINATION, null
        );

        OsrmTableResponseDTO response = new OsrmTableResponseDTO();

        response.setDistances(Arrays.asList(
                Arrays.asList(0.0, 10000.0, null),
                Arrays.asList(11000.0, 0.0, 9000.0),
                Arrays.asList(null, 9500.0, 0.0)
        ));

        response.setDurations(Arrays.asList(
                Arrays.asList(0.0, 600.0, null),
                Arrays.asList(660.0, 0.0, 540.0),
                Arrays.asList(null, 570.0, 0.0)
        ));

        when(osrmService.getTable(anyList()))
                .thenReturn(response);

        Graph graph = graphBuilderService.buildGraph(
                List.of(start, charger, destination)
        );

        assertEquals(1, graph.getEdges(start).size());
        assertEquals(2, graph.getEdges(charger).size());
        assertEquals(1, graph.getEdges(destination).size());

        verify(osrmService, times(1)).getTable(anyList());
    }


    @Test
    void shouldRejectIncorrectMatrixDimensions() {

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode charger = new GraphNode(
                "CHARGER_1", 27.36, 68.53,
                NodeType.CHARGING_STATION, 1L
        );

        OsrmTableResponseDTO response = new OsrmTableResponseDTO();

        response.setDistances(List.of(
                List.of(0.0, 10000.0)
        ));

        response.setDurations(List.of(
                List.of(0.0, 600.0),
                List.of(700.0, 0.0)
        ));

        when(osrmService.getTable(anyList()))
                .thenReturn(response);

        assertThrows(
                IllegalStateException.class,
                () -> graphBuilderService.buildGraph(
                        List.of(start, charger)
                )
        );
    }

    @Test
    void shouldRejectNullOsrmResponse() {

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        when(osrmService.getTable(anyList()))
                .thenReturn(null);

        assertThrows(
                IllegalStateException.class,
                () -> graphBuilderService.buildGraph(
                        List.of(start)
                )
        );
    }


    @Test
    void shouldRejectNegativeDistanceInMatrix() {

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode charger = new GraphNode(
                "CHARGER_1", 27.36, 68.53,
                NodeType.CHARGING_STATION, 1L
        );

        OsrmTableResponseDTO response = new OsrmTableResponseDTO();

        response.setDistances(List.of(
                List.of(0.0, -100.0),
                List.of(100.0, 0.0)
        ));

        response.setDurations(List.of(
                List.of(0.0, 600.0),
                List.of(700.0, 0.0)
        ));

        when(osrmService.getTable(anyList()))
                .thenReturn(response);

        assertThrows(
                IllegalStateException.class,
                () -> graphBuilderService.buildGraph(
                        List.of(start, charger)
                )
        );
    }


    @Test
    void shouldRejectInconsistentDistanceAndDuration() {

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode destination = new GraphNode(
                "DESTINATION", 27.36, 68.53,
                NodeType.DESTINATION, null
        );

        OsrmTableResponseDTO response = new OsrmTableResponseDTO();

        response.setDistances(List.of(
                List.of(0.0, 10000.0),
                List.of(11000.0, 0.0)
        ));

        response.setDurations(List.of(
                java.util.Arrays.asList(0.0, null),
                List.of(660.0, 0.0)
        ));

        when(osrmService.getTable(anyList()))
                .thenReturn(response);

        assertThrows(
                IllegalStateException.class,
                () -> graphBuilderService.buildGraph(
                        List.of(start, destination)
                )
        );

        verify(osrmService, times(1)).getTable(anyList());
    }

    private Station station(Long id, Double latitude, Double longitude) {
        Station station = new Station();
        station.setId(id);
        station.setLatitude(latitude);
        station.setLongitude(longitude);
        return station;
    }

    @Test
    void shouldConvertDatabaseStationWithoutCallingOsrm() {
        Station station = station(156L, 27.35, 68.52);
        station.setExternalId("provider-id");
        GraphNode node = graphBuilderService.convertStationToNode(station);

        assertEquals("CHARGER_156", node.getId());
        assertEquals(Long.valueOf(156), node.getStationId());
        assertEquals(NodeType.CHARGING_STATION, node.getType());
        assertEquals(27.35, node.getLatitude());
        assertEquals(68.52, node.getLongitude());
        verifyNoInteractions(osrmService);
    }

    @Test
    void shouldKeepDifferentIdsAtTheSameLocationInInputOrder() {
        var nodes = graphBuilderService.convertStationsToNodes(List.of(
                station(9L, 27.35, 68.52), station(2L, 27.35, 68.52)));

        assertEquals(List.of(9L, 2L), nodes.stream().map(GraphNode::getStationId).toList());
        assertThrows(UnsupportedOperationException.class, nodes::clear);
        verifyNoInteractions(osrmService);
    }

    @Test
    void shouldRejectDuplicateStationIdsEvenWhenCoordinatesDiffer() {
        var stations = List.of(station(9L, 27.35, 68.52), station(9L, 28.0, 67.1));
        assertThrows(IllegalArgumentException.class,
                () -> graphBuilderService.convertStationsToNodes(stations));
        verifyNoInteractions(osrmService);
    }

    @Test
    void shouldAllowEmptyButRejectNullStationInput() {
        assertTrue(graphBuilderService.convertStationsToNodes(List.of()).isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> graphBuilderService.convertStationsToNodes(null));
        assertThrows(IllegalArgumentException.class,
                () -> graphBuilderService.convertStationsToNodes(
                        Arrays.asList(station(1L, 1.0, 2.0), null)));
        verifyNoInteractions(osrmService);
    }

    @Test
    void shouldRejectUnsavedOrInvalidStationsBeforeUnboxing() {
        for (Station invalid : List.of(
                station(null, 27.0, 68.0), station(0L, 27.0, 68.0),
                station(-1L, 27.0, 68.0), station(1L, null, 68.0),
                station(1L, 27.0, null), station(1L, 91.0, 68.0),
                station(1L, 27.0, -181.0), station(1L, Double.NaN, 68.0),
                station(1L, 27.0, Double.POSITIVE_INFINITY))) {
            assertThrows(IllegalArgumentException.class,
                    () -> graphBuilderService.convertStationToNode(invalid));
        }
        verifyNoInteractions(osrmService);
    }

    @Test
    void conversionShouldNeverSilentlyTruncateStations() {
        var stations = new java.util.ArrayList<Station>();
        for (long id = 1; id <= 25; id++) {
            stations.add(station(id, 27.35, 68.52));
        }
        assertEquals(25, graphBuilderService.convertStationsToNodes(stations).size());
        verifyNoInteractions(osrmService);
    }

    @Test
    void shouldRejectNonFiniteMatrixValuesAndBrokenRows() {
        GraphNode start = new GraphNode("START", 27, 68, NodeType.START, null);
        GraphNode end = new GraphNode("DESTINATION", 28, 68, NodeType.DESTINATION, null);
        OsrmTableResponseDTO table = new OsrmTableResponseDTO();
        table.setDistances(List.of(List.of(0.0, 100.0), List.of(150.0, 0.0)));
        when(osrmService.getTable(anyList())).thenReturn(table);
        for (List<Double> badRow : Arrays.asList(
                null, List.of(0.0), List.of(0.0, Double.NaN),
                List.of(0.0, Double.POSITIVE_INFINITY), List.of(0.0, -1.0))) {
            table.setDurations(Arrays.asList(badRow, List.of(30.0, 0.0)));
            assertThrows(IllegalStateException.class,
                    () -> graphBuilderService.buildGraph(List.of(start, end)));
        }
    }
}