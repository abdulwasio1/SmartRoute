
package com.smartRoute.services;

import com.smartRoute.Algorithums.Graph;
import com.smartRoute.Algorithums.GraphNode;
import com.smartRoute.Algorithums.NodeType;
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
    void shouldRejectMoreThanTwentyNodes() {

        List<GraphNode> nodes = new java.util.ArrayList<>();

        for (int i = 0; i < 21; i++) {

            nodes.add(new GraphNode(
                    "NODE_" + i,
                    27.35,
                    68.52,
                    NodeType.CHARGING_STATION,
                    (long) i
            ));
        }

        assertThrows(
                IllegalArgumentException.class,
                () -> graphBuilderService.buildGraph(nodes)
        );

        verifyNoInteractions(osrmService);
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





}
