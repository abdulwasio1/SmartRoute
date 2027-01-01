
package com.smartRoute.Algorithums;

import com.smartRoute.dto.osrm.OsrmTableResponseDTO;
import org.junit.jupiter.api.Test;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

import static org.junit.jupiter.api.Assertions.*;

class GraphTest {

    @Test
    void shouldAddNodeToGraph() {

        Graph graph = new Graph();

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        graph.addNode(start);

        assertEquals(1, graph.getNodes().size());
        assertTrue(graph.getNodes().contains(start));
    }

    @Test
    void shouldAddEdgeBetweenNodes() {

        Graph graph = new Graph();

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode charger = new GraphNode(
                "CHARGER_1", 27.36, 68.53,
                NodeType.CHARGING_STATION, 1L
        );

        graph.addEdge(start, charger, 80000, 3600);

        assertEquals(1, graph.getEdges(start).size());

        GraphEdge edge = graph.getEdges(start).get(0);

        assertEquals(charger, edge.getDestination());
        assertEquals(80000, edge.getDistanceMeters());
        assertEquals(3600, edge.getDurationSeconds());
    }

    @Test
    void shouldTreatNodesWithSameIdAsEqual() {

        GraphNode node1 = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode node2 = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        assertEquals(node1, node2);
        assertEquals(node1.hashCode(), node2.hashCode());
    }

    @Test
    void shouldNotCreateReverseEdgeAutomatically() {

        Graph graph = new Graph();

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode charger = new GraphNode(
                "CHARGER_1", 27.36, 68.53,
                NodeType.CHARGING_STATION, 1L
        );

        graph.addEdge(start, charger, 80000, 3600);

        assertEquals(1, graph.getEdges(start).size());
        assertTrue(graph.getEdges(charger).isEmpty());
    }

    @Test
    void shouldRejectNullNode() {

        Graph graph = new Graph();

        assertThrows(
                IllegalArgumentException.class,
                () -> graph.addNode(null)
        );
    }

    @Test
    void shouldRejectEmptyNodeId() {

        Graph graph = new Graph();

        GraphNode node = new GraphNode(
                "", 27.35, 68.52,
                NodeType.START, null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> graph.addNode(node)
        );
    }

    @Test
    void shouldRejectInvalidLatitude() {

        Graph graph = new Graph();

        GraphNode node = new GraphNode(
                "START", 100, 68.52,
                NodeType.START, null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> graph.addNode(node)
        );
    }

    @Test
    void shouldRejectInvalidLongitude() {

        Graph graph = new Graph();

        GraphNode node = new GraphNode(
                "START", 27.35, 200,
                NodeType.START, null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> graph.addNode(node)
        );
    }

    @Test
    void shouldRejectNegativeDistance() {

        Graph graph = new Graph();

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode charger = new GraphNode(
                "CHARGER_1", 27.36, 68.53,
                NodeType.CHARGING_STATION, 1L
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> graph.addEdge(start, charger, -100, 3600)
        );
    }

    @Test
    void shouldRejectNegativeDuration() {

        Graph graph = new Graph();

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode charger = new GraphNode(
                "CHARGER_1", 27.36, 68.53,
                NodeType.CHARGING_STATION, 1L
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> graph.addEdge(start, charger, 80000, -3600)
        );
    }

    @Test
    void shouldRejectInfiniteDistance() {

        Graph graph = new Graph();

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode charger = new GraphNode(
                "CHARGER_1", 27.36, 68.53,
                NodeType.CHARGING_STATION, 1L
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> graph.addEdge(
                        start, charger, Double.POSITIVE_INFINITY, 3600
                )
        );
    }


    @Test
    void shouldRejectDuplicateEdge() {

        Graph graph = new Graph();

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode charger = new GraphNode(
                "CHARGER_1", 27.36, 68.53,
                NodeType.CHARGING_STATION, 1L
        );

        graph.addEdge(start, charger, 10000, 600);

        assertThrows(
                IllegalArgumentException.class,
                () -> graph.addEdge(start, charger, 12000, 700)
        );
    }

    @Test
    void shouldNotAllowExternalModificationOfEdges() {

        Graph graph = new Graph();

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        GraphNode charger = new GraphNode(
                "CHARGER_1", 27.36, 68.53,
                NodeType.CHARGING_STATION, 1L
        );

        graph.addEdge(start, charger, 10000, 600);

        assertThrows(
                UnsupportedOperationException.class,
                () -> graph.getEdges(start).clear()
        );
    }

    @Test
    void shouldNotAllowExternalModificationOfNodes() {

        Graph graph = new Graph();

        GraphNode start = new GraphNode(
                "START", 27.35, 68.52,
                NodeType.START, null
        );

        graph.addNode(start);

        assertThrows(
                UnsupportedOperationException.class,
                () -> graph.getNodes().clear()
        );
    }

    @Test
    void shouldRejectNaNCoordinates() {

        Graph graph = new Graph();

        GraphNode node = new GraphNode(
                "START",
                Double.NaN,
                68.52,
                NodeType.START,
                null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> graph.addNode(node)
        );
    }







}
