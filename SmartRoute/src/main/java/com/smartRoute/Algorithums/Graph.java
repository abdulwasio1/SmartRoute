
package com.smartRoute.Algorithums;

import java.util.*;

public class Graph {

    private final Map<GraphNode, List<GraphEdge>> adjacencyList;

    public Graph() {
        this.adjacencyList = new LinkedHashMap<>();
    }

    // Add a node
    public void addNode(GraphNode node) {

        if (node == null) {
            throw new IllegalArgumentException(
                    "Graph node cannot be null."
            );
        }

        if (node.getId() == null || node.getId().isBlank()) {
            throw new IllegalArgumentException(
                    "Graph node ID cannot be null or empty."
            );
        }

        if (node.getType() == null) {
            throw new IllegalArgumentException(
                    "Graph node type cannot be null."
            );
        }

        if (!Double.isFinite(node.getLatitude()) ||
                node.getLatitude() < -90 ||
                node.getLatitude() > 90) {
            throw new IllegalArgumentException(
                    "Invalid latitude."
            );
        }

        if (!Double.isFinite(node.getLongitude()) ||
                node.getLongitude() < -180 ||
                node.getLongitude() > 180) {
            throw new IllegalArgumentException(
                    "Invalid longitude."
            );
        }

        adjacencyList.putIfAbsent(node, new ArrayList<>());
    }

    // Add a directed edge
    public void addEdge(
            GraphNode source,
            GraphNode destination,
            double distanceMeters,
            double durationSeconds) {

        if (source == null || destination == null) {
            throw new IllegalArgumentException(
                    "Source and destination cannot be null."
            );
        }

        if (!Double.isFinite(distanceMeters) || distanceMeters < 0) {
            throw new IllegalArgumentException(
                    "Distance must be a valid non-negative number."
            );
        }

        if (!Double.isFinite(durationSeconds) || durationSeconds < 0) {
            throw new IllegalArgumentException(
                    "Duration must be a valid non-negative number."
            );
        }

        addNode(source);
        addNode(destination);

        List<GraphEdge> edges = adjacencyList.get(source);

        // Prevent duplicate connections
        for (GraphEdge existingEdge : edges) {

            if (existingEdge.getDestination().equals(destination)) {
                throw new IllegalArgumentException(
                        "Connection already exists between these nodes."
                );
            }
        }

        edges.add(new GraphEdge(
                destination,
                distanceMeters,
                durationSeconds
        ));
    }

    // Get outgoing edges of a node
    public List<GraphEdge> getEdges(GraphNode node) {

        if (node == null) {
            throw new IllegalArgumentException(
                    "Graph node cannot be null."
            );
        }

        List<GraphEdge> edges = adjacencyList.get(node);

        if (edges == null) {
            return Collections.emptyList();
        }

        return Collections.unmodifiableList(edges);
    }

    // Get all graph nodes
    public Set<GraphNode> getNodes() {

        return Collections.unmodifiableSet(
                new LinkedHashSet<>(adjacencyList.keySet())
        );
    }
}
