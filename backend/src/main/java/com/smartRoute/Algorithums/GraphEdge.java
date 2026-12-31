
package com.smartRoute.Algorithums;

public class GraphEdge {

    private final GraphNode destination;
    private final double distanceMeters;
    private final double durationSeconds;

    public GraphEdge(
            GraphNode destination,
            double distanceMeters,
            double durationSeconds) {

        if (destination == null) {
            throw new IllegalArgumentException(
                    "Destination cannot be null."
            );
        }

        if (!Double.isFinite(distanceMeters) || distanceMeters < 0) {
            throw new IllegalArgumentException(
                    "Invalid distance."
            );
        }

        if (!Double.isFinite(durationSeconds) || durationSeconds < 0) {
            throw new IllegalArgumentException(
                    "Invalid duration."
            );
        }

        this.destination = destination;
        this.distanceMeters = distanceMeters;
        this.durationSeconds = durationSeconds;
    }

    public GraphNode getDestination() {
        return destination;
    }

    public double getDistanceMeters() {
        return distanceMeters;
    }

    public double getDurationSeconds() {
        return durationSeconds;
    }
}
