package com.smartRoute.services;

import com.smartRoute.Algorithums.Graph;
import com.smartRoute.Algorithums.GraphNode;
import com.smartRoute.Algorithums.NodeType;
import com.smartRoute.dto.osrm.OsrmRouteResponseDTO;
import com.smartRoute.entity.Station;
import com.smartRoute.repository.StationRepository;
import com.smartRoute.services.StationFilteringService.Corridor;
import com.smartRoute.services.StationFilteringService.Match;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class EvGraphService {

    private static final double DEFAULT_RADIUS_KM = 10.0;
    private static final Set<String> UNUSABLE = Set.of(
            "offline", "unavailable", "closed", "inactive", "disabled", "faulted",
            "maintenance", "under_maintenance", "out_of_service", "out_of_order");

    private final OsrmService osrm;
    private final StationRepository repository;
    private final StationFilteringService filtering;
    private final GraphBuilderService builder;

    public EvGraphService(OsrmService osrm, StationRepository repository,
                          StationFilteringService filtering, GraphBuilderService builder) {
        this.osrm = osrm;
        this.repository = repository;
        this.filtering = filtering;
        this.builder = builder;
    }

    public record Result(Graph graph, GraphNode start, GraphNode destination,
                         int candidateCount, int selectedCount) {
        public boolean selectionLimited() {
            return selectedCount < candidateCount;
        }
    }

    public Result buildEvGraph(double startLatitude, double startLongitude,
                               double destinationLatitude, double destinationLongitude) {
        return buildEvGraph(startLatitude, startLongitude,
                destinationLatitude, destinationLongitude, DEFAULT_RADIUS_KM);
    }

    /** Inputs use latitude, longitude. Only the OSRM boundary reverses that order. */
    public Result buildEvGraph(double startLatitude, double startLongitude,
                               double destinationLatitude, double destinationLongitude,
                               double radiusKm) {
        return buildEvGraph(startLatitude, startLongitude, destinationLatitude, destinationLongitude,
                radiusKm, List.of());
    }

    Result buildEvGraph(double startLatitude, double startLongitude, double destinationLatitude,
                        double destinationLongitude, double radiusKm, List<Long> pins) {
        if (new java.util.HashSet<>(pins).size() != pins.size())
            throw new IllegalArgumentException("Choose distinct charging stops.");
        StationFilteringService.validateRadius(radiusKm);
        GraphBuilderService.validateCoordinates(startLatitude, startLongitude, "START");
        GraphBuilderService.validateCoordinates(destinationLatitude, destinationLongitude, "DESTINATION");

        OsrmRouteResponseDTO response = osrm.getRoute(
                startLongitude, startLatitude, destinationLongitude, destinationLatitude);
        if (response == null || response.getRoutes() == null || response.getRoutes().isEmpty()
                || response.getRoutes().getFirst() == null) {
            throw new IllegalStateException("OSRM returned no route for graph construction.");
        }

        // The primary driving route defines the search corridor for this graph.
        var geometry = response.getRoutes().getFirst().getGeometry();
        if (geometry == null) {
            throw new IllegalStateException("OSRM returned no route geometry.");
        }
        List<Station> stations = repository.findAll().stream()
                .filter(EvGraphService::eligible)
                .toList();

        Corridor corridor;
        try {
            corridor = filtering.locateStations(stations, geometry, radiusKm);
        } catch (IllegalArgumentException ex) {
            // Radius and endpoints were already validated before the OSRM request.
            throw new IllegalStateException("Invalid route geometry received from OSRM.", ex);
        }

        // Preserve ordered manual stops, including eligible stops outside the primary corridor.
        List<Station> selected = new ArrayList<>();
        for (Long id : pins) {
            selected.add(stations.stream().filter(s -> s.getId().equals(id)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Selected charger is no longer eligible.")));
        }
        Set<Long> pinned = new java.util.HashSet<>(pins);
        corridor.matches().stream()
                .filter(m -> !pinned.contains(m.station().getId()))
                .sorted(Comparator.comparingDouble(Match::progressKm).thenComparing(PREFERENCE))
                .map(Match::station)
                .forEach(selected::add);
        GraphNode start = new GraphNode("START", startLatitude, startLongitude, NodeType.START, null);
        GraphNode destination = new GraphNode("DESTINATION", destinationLatitude,
                destinationLongitude, NodeType.DESTINATION, null);

        List<GraphNode> nodes = new ArrayList<>(selected.size() + 2);
        nodes.add(start);
        nodes.addAll(builder.convertStationsToNodes(selected));
        nodes.add(destination);

        Graph graph = builder.buildGraph(nodes);
        if (!pins.isEmpty()) graph = forcePrefix(graph, start, pins);
        return new Result(graph, start, destination, selected.size(), nodes.size() - 2);
    }

    // Force only the prefix. Dijkstra optimizes the remainder from the last selected charger.
    private Graph forcePrefix(Graph graph, GraphNode start, List<Long> pins) {
        Graph constrained = new Graph();
        java.util.Map<Long, Long> nextStop = new java.util.HashMap<>();
        for (int i=1; i<pins.size(); i++) nextStop.put(pins.get(i-1), pins.get(i));
        for (GraphNode node : graph.getNodes()) {
            constrained.addNode(node);
            Long required = node.equals(start) ? pins.getFirst() : nextStop.get(node.getStationId());
            for (var edge : graph.getEdges(node)) {
                GraphNode to = edge.getDestination();
                if (required != null) {
                    if (!required.equals(to.getStationId())) continue;
                } else if (to.equals(start) || (to.getStationId() != null && pins.contains(to.getStationId()))) {
                    continue;
                }
                constrained.addEdge(node, to, edge.getDistanceMeters(), edge.getDurationSeconds());
            }
        }
        return constrained;
    }

    // This project's stations table contains EV chargers. Type is the access category.
    // Unknown availability and missing power are common in the PakEV register.
    static boolean eligible(Station station) {
        if (station == null || station.getId() == null || station.getId() <= 0
                || station.getType() == null || !"public".equalsIgnoreCase(station.getType().strip())) {
            return false;
        }
        String status = station.getStatus();
        return status == null || !UNUSABLE.contains(status.strip().toLowerCase(Locale.ROOT)
                .replace(' ', '_').replace('-', '_'));
    }

    private static final Comparator<Match> PREFERENCE = Comparator
            .comparingDouble(Match::distanceKm)
            .thenComparing(m -> m.station().getPowerKw(),
                    Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(m -> m.station().getId());
}