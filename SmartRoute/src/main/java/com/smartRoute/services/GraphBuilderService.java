package com.smartRoute.services;

import com.smartRoute.Algorithums.Graph;
import com.smartRoute.Algorithums.GraphNode;
import com.smartRoute.Algorithums.NodeType;
import com.smartRoute.entity.Station;
import com.smartRoute.dto.osrm.OsrmRouteResponseDTO;
import com.smartRoute.dto.osrm.OsrmTableResponseDTO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class GraphBuilderService {

    // A single OSRM Table request can contain two blocks.
    private static final int BLOCK_SIZE = OsrmService.TABLE_LIMIT / 2;

    private final OsrmService osrmService;

    public GraphBuilderService(OsrmService osrmService) {
        this.osrmService = osrmService;
    }

    /** Convert a persisted EV station. Its database ID is independent of the PakEV UUID. */
    public GraphNode convertStationToNode(Station station) {
        if (station == null) {
            throw new IllegalArgumentException("Station cannot be null.");
        }

        Long id = station.getId();
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("A positive station ID is required.");
        }

        String nodeId = "CHARGER_" + id;
        Double latitude = station.getLatitude();
        Double longitude = station.getLongitude();
        validateCoordinates(latitude, longitude, nodeId);

        return new GraphNode(nodeId, latitude, longitude, NodeType.CHARGING_STATION, id);
    }

    /** Preserve distinct IDs at the same site. Selection is a separate step. */
    public List<GraphNode> convertStationsToNodes(List<Station> stations) {
        if (stations == null) {
            throw new IllegalArgumentException("Station list cannot be null.");
        }

        List<GraphNode> nodes = new ArrayList<>(stations.size());
        Set<Long> seen = new HashSet<>();
        for (Station station : stations) {
            GraphNode node = convertStationToNode(station);
            if (!seen.add(node.getStationId())) {
                throw new IllegalArgumentException("Duplicate station ID: " + node.getStationId());
            }
            nodes.add(node);
        }
        return List.copyOf(nodes);
    }

    static void validateCoordinates(Double latitude, Double longitude, String nodeId) {
        if (latitude == null || !Double.isFinite(latitude) || latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException("Invalid latitude: " + nodeId);
        }
        if (longitude == null || !Double.isFinite(longitude) || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Invalid longitude: " + nodeId);
        }
    }

    public void connectNodes(
            Graph graph,
            GraphNode source,
            GraphNode destination) {

        if (graph == null) {
            throw new IllegalArgumentException(
                    "Graph cannot be null."
            );
        }

        if (source == null || destination == null) {
            throw new IllegalArgumentException(
                    "Source and destination cannot be null."
            );
        }

        validateCoordinates(source.getLatitude(), source.getLongitude(), source.getId());
        validateCoordinates(destination.getLatitude(), destination.getLongitude(), destination.getId());

        OsrmRouteResponseDTO response = osrmService.getRoute(
                source.getLongitude(),
                source.getLatitude(),
                destination.getLongitude(),
                destination.getLatitude()
        );

        if (response == null ||
                response.getRoutes() == null ||
                response.getRoutes().isEmpty() || response.getRoutes().get(0) == null) {

            throw new IllegalStateException(
                    "OSRM returned no routes."
            );
        }

        var route = response.getRoutes().get(0);

        graph.addEdge(
                source,
                destination,
                route.getDistance(),
                route.getDuration()
        );
    }

    public Graph buildGraph(List<GraphNode> nodes) {

        if (nodes == null || nodes.isEmpty()) {
            throw new IllegalArgumentException(
                    "Node list cannot be null or empty."
            );
        }

        Set<String> nodeIds = new HashSet<>();

        // Validate all nodes before calling OSRM
        for (GraphNode node : nodes) {

            if (node == null) {
                throw new IllegalArgumentException(
                        "Node list cannot contain null nodes."
                );
            }

            if (node.getId() == null || node.getId().isBlank()) {
                throw new IllegalArgumentException(
                        "Node ID cannot be empty."
                );
            }

            if (!nodeIds.add(node.getId())) {
                throw new IllegalArgumentException(
                        "Duplicate node ID: " + node.getId()
                );
            }

            if (node.getType() == null) {
                throw new IllegalArgumentException(
                        "Node type cannot be null."
                );
            }

            validateCoordinates(node.getLatitude(), node.getLongitude(), node.getId());
        }

        Graph graph = new Graph();
        nodes.forEach(graph::addNode);
        if (nodes.size() <= OsrmService.TABLE_LIMIT) {
            addBatch(graph, nodes, nodes.size(), true, false);
            return graph;
        }

        // Each unordered pair of blocks supplies both directions. Include
        // internal edges only the first time their block participates.
        for (int left = 0; left < nodes.size(); left += BLOCK_SIZE) {
            int split = left + BLOCK_SIZE;
            for (int right = split; right < nodes.size(); right += BLOCK_SIZE) {
                int end = Math.min(right + BLOCK_SIZE, nodes.size());
                List<GraphNode> batch = new ArrayList<>(OsrmService.TABLE_LIMIT);
                batch.addAll(nodes.subList(left, split));
                batch.addAll(nodes.subList(right, end));
                addBatch(graph, batch, BLOCK_SIZE, left == 0 && right == split, left == 0);
            }
        }
        return graph;
    }

    private void addBatch(Graph graph, List<GraphNode> nodes, int split,
                          boolean includeLeft, boolean includeRight) {
        List<double[]> coordinates = nodes.stream()
                .map(node -> new double[]{node.getLongitude(), node.getLatitude()})
                .toList();
        OsrmTableResponseDTO response = osrmService.getTable(coordinates);
        int size = nodes.size();
        if (response == null || response.getDistances() == null || response.getDurations() == null
                || response.getDistances().size() != size || response.getDurations().size() != size) {
            throw new IllegalStateException("Invalid OSRM table dimensions.");
        }
        for (int i = 0; i < size; i++) {
            List<Double> distances = response.getDistances().get(i);
            List<Double> durations = response.getDurations().get(i);
            if (distances == null || durations == null || distances.size() != size || durations.size() != size) {
                throw new IllegalStateException("Invalid OSRM matrix row.");
            }
            for (int j = 0; j < size; j++) {
                Double metres = distances.get(j);
                Double seconds = durations.get(j);
                if (metres == null && seconds == null) continue;
                if (metres == null || seconds == null || !Double.isFinite(metres)
                        || !Double.isFinite(seconds) || metres < 0 || seconds < 0) {
                    throw new IllegalStateException("Invalid OSRM distance or duration.");
                }
                if (i == j) continue;
                if (i < split && j < split && !includeLeft) continue;
                if (i >= split && j >= split && !includeRight) continue;
                graph.addEdge(nodes.get(i), nodes.get(j), metres, seconds);
            }
        }
    }
}