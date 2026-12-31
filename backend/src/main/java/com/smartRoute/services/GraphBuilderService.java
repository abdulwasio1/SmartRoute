
package com.smartRoute.services;

import com.smartRoute.Algorithums.Graph;
import com.smartRoute.Algorithums.GraphNode;
import com.smartRoute.dto.osrm.OsrmRouteResponseDTO;
import com.smartRoute.dto.osrm.OsrmTableResponseDTO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class GraphBuilderService {

    private static final int MAX_NODES = 20;

    private final OsrmService osrmService;

    public GraphBuilderService(OsrmService osrmService) {
        this.osrmService = osrmService;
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

        OsrmRouteResponseDTO response = osrmService.getRoute(
                source.getLongitude(),
                source.getLatitude(),
                destination.getLongitude(),
                destination.getLatitude()
        );

        if (response == null ||
                response.getRoutes() == null ||
                response.getRoutes().isEmpty()) {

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

        if (nodes.size() > MAX_NODES) {
            throw new IllegalArgumentException(
                    "Maximum 20 graph nodes are allowed."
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

            if (!Double.isFinite(node.getLatitude()) ||
                    node.getLatitude() < -90 ||
                    node.getLatitude() > 90) {

                throw new IllegalArgumentException(
                        "Invalid latitude: " + node.getId()
                );
            }

            if (!Double.isFinite(node.getLongitude()) ||
                    node.getLongitude() < -180 ||
                    node.getLongitude() > 180) {

                throw new IllegalArgumentException(
                        "Invalid longitude: " + node.getId()
                );
            }
        }

        // Prepare coordinates in the same order as nodes
        List<double[]> coordinates = new ArrayList<>();

        for (GraphNode node : nodes) {
            coordinates.add(new double[]{
                    node.getLongitude(),
                    node.getLatitude()
            });
        }

        // Request distance and duration matrices
        OsrmTableResponseDTO response =
                osrmService.getTable(coordinates);

        // Validate the complete response
        if (response == null ||
                response.getDistances() == null ||
                response.getDurations() == null) {

            throw new IllegalStateException(
                    "OSRM returned an incomplete table response."
            );
        }

        int size = nodes.size();

        if (response.getDistances().size() != size ||
                response.getDurations().size() != size) {

            throw new IllegalStateException(
                    "OSRM returned an incorrect matrix size."
            );
        }

        // Validate every matrix row before building the graph
        for (int i = 0; i < size; i++) {

            List<Double> distanceRow =
                    response.getDistances().get(i);

            List<Double> durationRow =
                    response.getDurations().get(i);

            if (distanceRow == null ||
                    durationRow == null ||
                    distanceRow.size() != size ||
                    durationRow.size() != size) {

                throw new IllegalStateException(
                        "OSRM returned an invalid matrix row."
                );
            }

            for (int j = 0; j < size; j++) {

                Double distance = distanceRow.get(j);
                Double duration = durationRow.get(j);

                // Reject inconsistent null values
                if ((distance == null && duration != null) ||
                        (distance != null && duration == null)) {

                    throw new IllegalStateException(
                            "OSRM returned inconsistent distance and duration data."
                    );
                }

                // Both null means no road connection
                if (distance == null && duration == null) {
                    continue;
                }

                if (!Double.isFinite(distance) || distance < 0 ||
                        !Double.isFinite(duration) || duration < 0) {

                    throw new IllegalStateException(
                            "OSRM returned invalid distance or duration."
                    );
                }
            }
        }

        // Create graph after successful validation
        Graph graph = new Graph();

        for (GraphNode node : nodes) {
            graph.addNode(node);
        }

        // Convert matrices into directed graph edges
        for (int i = 0; i < size; i++) {

            for (int j = 0; j < size; j++) {

                if (i == j) {
                    continue;
                }

                Double distance =
                        response.getDistances().get(i).get(j);

                Double duration =
                        response.getDurations().get(i).get(j);

                // Skip unreachable connections
                if (distance == null && duration == null) {
                    continue;
                }

                graph.addEdge(
                        nodes.get(i),
                        nodes.get(j),
                        distance,
                        duration
                );
            }
        }

        return graph;
    }
}
