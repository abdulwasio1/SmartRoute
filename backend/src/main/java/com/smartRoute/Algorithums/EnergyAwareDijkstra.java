package com.smartRoute.Algorithums;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;

@Component
public class EnergyAwareDijkstra {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public EnergyRouteResult findRoute(
            Graph graph,
            GraphNode start,
            GraphNode destination,
            BigDecimal batteryCapacity,
            BigDecimal consumptionPerKm,
            BigDecimal currentEnergyPercentage
    ) {

        return findRoute(graph, start, destination, batteryCapacity, consumptionPerKm,
                currentEnergyPercentage, false);
    }

    private record Label(EnergyState state, int stops) {}

    public EnergyRouteResult findRoute(
            Graph graph, GraphNode start, GraphNode destination,
            BigDecimal batteryCapacity, BigDecimal consumptionPerKm,
            BigDecimal currentEnergyPercentage, boolean preferFewestStops) {

        return findRoute(graph, start, destination, batteryCapacity, consumptionPerKm,
                currentEnergyPercentage, preferFewestStops, ZERO);
    }

    public EnergyRouteResult findRoute(Graph graph, GraphNode start, GraphNode destination,
                                       BigDecimal batteryCapacity, BigDecimal consumptionPerKm, BigDecimal currentEnergyPercentage,
                                       boolean preferFewestStops, BigDecimal reserveKwh) {
        if (reserveKwh == null || reserveKwh.signum() < 0)
            throw new IllegalArgumentException("Invalid energy reserve.");
        validateInputs(
                graph, start, destination,
                batteryCapacity, consumptionPerKm,
                currentEnergyPercentage
        );

        BigDecimal initialEnergy = batteryCapacity
                .multiply(currentEnergyPercentage)
                .divide(HUNDRED);

        // All visited chargers leave at full capacity. Therefore one best label
        // per vertex suffices. Partial charging would require multiple labels.
        Comparator<Label> distance = Comparator.comparingDouble(l -> l.state().totalDistanceMeters());
        Comparator<Label> stops = Comparator.comparingInt(Label::stops);
        Comparator<Label> order = preferFewestStops
                ? stops.thenComparing(distance) : distance.thenComparing(stops);
        PriorityQueue<Label> queue = new PriorityQueue<>(order);
        Map<GraphNode, Label> best = new HashMap<>();

        EnergyState initialState = new EnergyState(
                start,
                0,
                0,
                initialEnergy,
                initialEnergy,
                null
        );

        Label initial = new Label(initialState, 0);
        queue.add(initial);
        best.put(start, initial);

        while (!queue.isEmpty()) {
            Label label = queue.poll();
            EnergyState current = label.state();
            if (best.get(current.node()) != label) {
                continue;
            }

            // Destination reached
            if (current.node().equals(destination)) {
                return buildResult(current, initialEnergy);
            }

            // Explore outgoing edges
            for (GraphEdge edge : graph.getEdges(current.node())) {

                GraphNode next = edge.getDestination();

                // EV graph supports charging stations and destination
                if (!next.equals(destination)
                        && next.getType() != NodeType.CHARGING_STATION) {
                    continue;
                }

                BigDecimal distanceKm = BigDecimal
                        .valueOf(edge.getDistanceMeters())
                        .movePointLeft(3);

                BigDecimal requiredEnergy =
                        distanceKm.multiply(consumptionPerKm);

                // Reject energy-infeasible connections
                if (current.departureEnergyKwh()
                        .compareTo(requiredEnergy.add(reserveKwh)) < 0) {
                    continue;
                }

                BigDecimal arrivalEnergy =
                        current.departureEnergyKwh()
                                .subtract(requiredEnergy);

                BigDecimal departureEnergy = arrivalEnergy;

                // Assume full recharge at charging stations
                if (!next.equals(destination)
                        && next.getType() == NodeType.CHARGING_STATION) {

                    departureEnergy = batteryCapacity;
                }

                double newDistance =
                        current.totalDistanceMeters()
                                + edge.getDistanceMeters();

                double newDuration =
                        current.totalDurationSeconds()
                                + edge.getDurationSeconds();

                int stopsUsed = label.stops() + (departureEnergy.compareTo(arrivalEnergy) > 0 ? 1 : 0);
                Label candidate = new Label(new EnergyState(next, newDistance, newDuration,
                        arrivalEnergy, departureEnergy, current), stopsUsed);
                Label previous = best.get(next);
                if (previous == null || order.compare(candidate, previous) < 0) {
                    best.put(next, candidate);
                    queue.add(candidate);
                }
            }
        }

        return new EnergyRouteResult(
                false,
                List.of(),
                List.of(),
                List.of(),
                0,
                0,
                initialEnergy,
                ZERO,
                ZERO,
                initialEnergy,
                "No energy-feasible route found in the constructed graph."
        );
    }

    private EnergyRouteResult buildResult(
            EnergyState destinationState,
            BigDecimal initialEnergy
    ) {

        List<EnergyState> states = new ArrayList<>();

        EnergyState current = destinationState;

        while (current != null) {
            states.add(current);
            current = current.previous();
        }

        Collections.reverse(states);

        List<GraphNode> path = new ArrayList<>();
        List<EnergyRouteLeg> legs = new ArrayList<>();
        List<GraphNode> chargingStops = new ArrayList<>();

        BigDecimal totalConsumedEnergy = ZERO;
        BigDecimal totalChargedEnergy = ZERO;

        for (EnergyState state : states) {
            path.add(state.node());
        }

        for (int i = 1; i < states.size(); i++) {

            EnergyState previous = states.get(i - 1);
            EnergyState next = states.get(i);

            BigDecimal consumedEnergy =
                    previous.departureEnergyKwh()
                            .subtract(next.arrivalEnergyKwh());

            BigDecimal chargedEnergy =
                    next.departureEnergyKwh()
                            .subtract(next.arrivalEnergyKwh());

            totalConsumedEnergy =
                    totalConsumedEnergy.add(consumedEnergy);

            totalChargedEnergy =
                    totalChargedEnergy.add(chargedEnergy);

            if (next.node().getType() == NodeType.CHARGING_STATION
                    && chargedEnergy.signum() > 0) {
                chargingStops.add(next.node());
            }

            legs.add(new EnergyRouteLeg(
                    previous.node(),
                    next.node(),
                    next.totalDistanceMeters()
                            - previous.totalDistanceMeters(),
                    next.totalDurationSeconds()
                            - previous.totalDurationSeconds(),
                    previous.departureEnergyKwh(),
                    consumedEnergy,
                    next.arrivalEnergyKwh(),
                    chargedEnergy
            ));
        }

        return new EnergyRouteResult(
                true,
                path,
                legs,
                chargingStops,
                destinationState.totalDistanceMeters(),
                destinationState.totalDurationSeconds(),
                initialEnergy,
                totalConsumedEnergy,
                totalChargedEnergy,
                destinationState.arrivalEnergyKwh(),
                "Energy-feasible route found successfully."
        );
    }

    private void validateInputs(
            Graph graph,
            GraphNode start,
            GraphNode destination,
            BigDecimal batteryCapacity,
            BigDecimal consumptionPerKm,
            BigDecimal percentage
    ) {

        if (graph == null || start == null || destination == null) {
            throw new IllegalArgumentException(
                    "Graph, start and destination are required."
            );
        }

        if (!graph.getNodes().contains(start)
                || !graph.getNodes().contains(destination)) {

            throw new IllegalArgumentException(
                    "Start and destination must exist in the graph."
            );
        }

        if (start.getType() != NodeType.START
                || destination.getType() != NodeType.DESTINATION) {

            throw new IllegalArgumentException(
                    "Invalid start or destination node type."
            );
        }

        if (batteryCapacity == null
                || batteryCapacity.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Battery capacity must be positive."
            );
        }

        if (consumptionPerKm == null
                || consumptionPerKm.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Energy consumption must be positive."
            );
        }

        if (percentage == null
                || percentage.compareTo(ZERO) < 0
                || percentage.compareTo(HUNDRED) > 0) {

            throw new IllegalArgumentException(
                    "Energy percentage must be between 0 and 100."
            );
        }
    }
}