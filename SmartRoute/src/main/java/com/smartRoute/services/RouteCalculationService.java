package com.smartRoute.services;

import com.smartRoute.Algorithums.EnergyRouteLeg;
import com.smartRoute.Algorithums.EnergyRouteResult;
import com.smartRoute.dto.route.*;
import com.smartRoute.dto.osrm.OsrmRouteDTO;
import com.smartRoute.entity.Station;
import com.smartRoute.entity.vehicle;
import com.smartRoute.entity.vehicleType;
import com.smartRoute.repository.StationRepository;
import com.smartRoute.repository.vehicleRepo;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class RouteCalculationService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal HUNDRED =
            BigDecimal.valueOf(100);

    private final vehicleRepo vehicleRepository;
    private final StationRepository stationRepository;
    private final EnergyAwareRoutingService energyRoutingService;
    private final OsrmService osrmService;

    public RouteCalculationService(
            vehicleRepo vehicleRepository,
            StationRepository stationRepository,
            EnergyAwareRoutingService energyRoutingService,
            OsrmService osrmService) {

        this.vehicleRepository = vehicleRepository;
        this.stationRepository = stationRepository;
        this.energyRoutingService = energyRoutingService;
        this.osrmService = osrmService;
    }

    // Main orchestration method
    public RouteCalculationResponseDTO calculateRoute(
            RouteCalculationRequestDTO request) {

        vehicle selectedVehicle = vehicleRepository
                .findById(request.vehicleId())
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Vehicle not found with ID: "
                                        + request.vehicleId()
                        )
                );

        RoutePointDTO origin = new RoutePointDTO(
                request.startLatitude().doubleValue(),
                request.startLongitude().doubleValue()
        );

        RoutePointDTO destination = new RoutePointDTO(
                request.destinationLatitude().doubleValue(),
                request.destinationLongitude().doubleValue()
        );

        if (vehicleType.isElectric(selectedVehicle.getType())) {
            return calculateEvRoute(
                    request, selectedVehicle,
                    origin, destination
            );
        }

        if (selectedVehicle.getType() == vehicleType.PETROL) {
            if (!request.pins().isEmpty() || request.reserve() != 0)
                throw new IllegalArgumentException("Charging stops and battery reserve require an EV.");
            return calculatePetrolRoute(
                    request, selectedVehicle,
                    origin, destination
            );
        }

        throw new IllegalStateException(
                "Unsupported vehicle type."
        );
    }

    // EV routing
    private RouteCalculationResponseDTO calculateEvRoute(
            RouteCalculationRequestDTO request,
            vehicle selectedVehicle,
            RoutePointDTO origin,
            RoutePointDTO destination) {

        EnergyAwareRoutingService.Result routingResult = energyRoutingService.calculateForVehicle(
                selectedVehicle, request.currentEnergyPercentage(), origin.latitude(), origin.longitude(),
                destination.latitude(), destination.longitude(), request.effectiveRadiusKm(),
                Boolean.TRUE.equals(request.preferFewestStops()), request.pins(), request.reserve());

        EnergyRouteResult route = routingResult.route();

        List<String> warnings = new ArrayList<>();

        warnings.add(
                "Energy consumption is estimated using "
                        + "the vehicle's baseline specifications."
        );

        warnings.add(
                "Charging station availability and connector "
                        + "compatibility are not guaranteed."
        );

        warnings.add(
                "Charging time is not included in driving duration."
        );

        warnings.add(
                request.reserve() == 0 ? "No minimum battery safety reserve is applied."
                        : "Minimum arrival reserve on every leg is " + request.reserve() + "%."
        );

        if (routingResult.selectionLimited()) {
            warnings.add(
                    "Station selection was limited by graph capacity."
            );
        }

        if (!route.journeyPossible()) {

            return unsuccessfulEvRoute(
                    request, selectedVehicle,
                    origin, destination,
                    routingResult, warnings,
                    "No energy-feasible route found "
                            + "within the constructed graph."
            );
        }

        List<RouteLegDTO> legs = new ArrayList<>();
        List<ChargingStopDTO> chargingStops = new ArrayList<>();
        List<RoutePointDTO> completeGeometry = new ArrayList<>();

        BigDecimal batteryCapacity =
                selectedVehicle.getBatteryCapacityKwh();

        BigDecimal consumption =
                selectedVehicle.getEnergyConsumptionKwhPerKm();

        BigDecimal reserveKwh = batteryCapacity.multiply(BigDecimal.valueOf(request.reserve(), 2));
        BigDecimal remainingEnergy = route.initialEnergyKwh();

        BigDecimal totalConsumed = ZERO;
        BigDecimal totalReplenished = ZERO;

        BigDecimal totalDistanceKm = ZERO;
        double totalDurationMinutes = 0;

        for (EnergyRouteLeg leg : route.legs()) {

            RoutePointDTO source = new RoutePointDTO(
                    leg.source().getLatitude(),
                    leg.source().getLongitude()
            );

            RoutePointDTO target = new RoutePointDTO(
                    leg.destination().getLatitude(),
                    leg.destination().getLongitude()
            );

            // Retrieve actual road geometry
            OsrmRouteDTO roadRoute = getRoadRoute(source, target);

            BigDecimal legDistance = BigDecimal.valueOf(roadRoute.getDistance()).movePointLeft(3);

            double durationMinutes =
                    roadRoute.getDuration() / 60.0;

            BigDecimal requiredEnergy = legDistance.multiply(consumption);

            // Revalidate energy using final route distance
            if (remainingEnergy.subtract(requiredEnergy).compareTo(reserveKwh) < 0) {

                warnings.add(
                        "Final road geometry differs from "
                                + "the graph distance estimates."
                );

                return unsuccessfulEvRoute(
                        request, selectedVehicle,
                        origin, destination,
                        routingResult, warnings,
                        "The selected route failed final "
                                + "energy feasibility verification."
                );
            }

            BigDecimal departureEnergy = remainingEnergy;

            BigDecimal arrivalEnergy =
                    remainingEnergy.subtract(requiredEnergy);

            BigDecimal replenishedEnergy = ZERO;

            remainingEnergy = arrivalEnergy;

            if (leg.destination().getType()
                    == com.smartRoute.Algorithums
                    .NodeType.CHARGING_STATION) {

                replenishedEnergy =
                        batteryCapacity.subtract(arrivalEnergy);

                remainingEnergy = batteryCapacity;

                if (replenishedEnergy.signum() > 0) {

                    Long stationId =
                            leg.destination().getStationId();

                    Station station = stationRepository
                            .findById(stationId)
                            .orElseThrow(() ->
                                    new IllegalStateException(
                                            "Selected charging station "
                                                    + "no longer exists."
                                    )
                            );

                    chargingStops.add(
                            new ChargingStopDTO(
                                    station.getId(),
                                    station.getName(),
                                    station.getCity(),
                                    station.getLatitude(),
                                    station.getLongitude(),
                                    station.getPowerKw(),
                                    station.getStatus(),
                                    round(arrivalEnergy),
                                    round(replenishedEnergy),
                                    round(remainingEnergy)
                            )
                    );
                }
            }

            List<RoutePointDTO> geometry =
                    extractGeometry(roadRoute);

            appendGeometry(completeGeometry, geometry);

            legs.add(new RouteLegDTO(
                    leg.source().getId(),
                    leg.destination().getId(),
                    legDistance.doubleValue(),
                    durationMinutes,
                    round(departureEnergy),
                    round(requiredEnergy),
                    round(arrivalEnergy),
                    round(replenishedEnergy),
                    geometry
            ));

            totalDistanceKm = totalDistanceKm.add(legDistance);
            totalDurationMinutes += durationMinutes;

            totalConsumed = totalConsumed.add(requiredEnergy);

            totalReplenished = totalReplenished.add(
                    replenishedEnergy
            );
        }

        return new RouteCalculationResponseDTO(
                request.vehicleId(),
                selectedVehicle.getName(),
                "EV",
                RouteStatus.FEASIBLE,
                true,
                totalDistanceKm.doubleValue(),
                totalDurationMinutes,
                round(route.initialEnergyKwh()),
                round(totalConsumed),
                round(totalReplenished),
                round(remainingEnergy),
                "kWh",
                origin,
                destination,
                routingResult.candidateStations(),
                routingResult.selectedStations(),
                routingResult.selectionLimited(),
                chargingStops,
                legs,
                completeGeometry,
                warnings,
                "Energy-feasible route calculated successfully."
        );
    }

    // Petrol direct-route calculation
    private RouteCalculationResponseDTO calculatePetrolRoute(
            RouteCalculationRequestDTO request,
            vehicle selectedVehicle,
            RoutePointDTO origin,
            RoutePointDTO destination) {

        BigDecimal tankCapacity =
                selectedVehicle.getFuelTankCapacityLitres();

        BigDecimal efficiency =
                selectedVehicle.getFuelConsumptionKmPerLitres();

        if (tankCapacity == null
                || tankCapacity.signum() <= 0
                || efficiency == null
                || efficiency.signum() <= 0) {

            throw new IllegalStateException(
                    "Invalid petrol vehicle specifications."
            );
        }

        OsrmRouteDTO roadRoute =
                getRoadRoute(origin, destination);

        double durationMinutes =
                roadRoute.getDuration() / 60.0;

        BigDecimal distance = BigDecimal
                .valueOf(roadRoute.getDistance())
                .movePointLeft(3);

        BigDecimal availableFuel = tankCapacity
                .multiply(request.currentEnergyPercentage())
                .divide(HUNDRED);

        BigDecimal requiredFuel = distance.divide(
                efficiency, 12, RoundingMode.HALF_UP
        );

        boolean possible = availableFuel
                .multiply(efficiency)
                .compareTo(distance) >= 0;

        BigDecimal remainingFuel = possible
                ? availableFuel.subtract(requiredFuel).max(ZERO)
                : ZERO;

        List<RoutePointDTO> geometry =
                extractGeometry(roadRoute);

        List<RouteLegDTO> legs = possible
                ? List.of(new RouteLegDTO(
                "START",
                "DESTINATION",
                distance.doubleValue(),
                durationMinutes,
                round(availableFuel),
                round(requiredFuel),
                round(remainingFuel),
                ZERO,
                geometry
        ))
                : List.of();

        List<String> warnings = List.of(
                "Petrol station recommendations are not available.",
                "Fuel consumption is based on baseline specifications.",
                "No minimum fuel safety reserve is applied."
        );

        return new RouteCalculationResponseDTO(
                request.vehicleId(),
                selectedVehicle.getName(),
                "PETROL",
                possible
                        ? RouteStatus.FEASIBLE
                        : RouteStatus.INSUFFICIENT_FUEL,
                possible,
                distance.doubleValue(),
                durationMinutes,
                round(availableFuel),
                round(requiredFuel),
                ZERO,
                possible ? round(remainingFuel) : null,
                "litres",
                origin,
                destination,
                0,
                0,
                false,
                List.of(),
                legs,
                geometry,
                warnings,
                possible
                        ? "Direct journey is feasible."
                        : "Insufficient fuel for the direct journey."
        );
    }

    // Unsuccessful EV route response
    private RouteCalculationResponseDTO unsuccessfulEvRoute(
            RouteCalculationRequestDTO request,
            vehicle selectedVehicle,
            RoutePointDTO origin,
            RoutePointDTO destination,
            EnergyAwareRoutingService.Result routingResult,
            List<String> warnings,
            String message) {

        return new RouteCalculationResponseDTO(
                request.vehicleId(),
                selectedVehicle.getName(),
                "EV",
                RouteStatus.NO_FEASIBLE_ROUTE_FOUND,
                false,
                null,
                null,
                round(routingResult.route().initialEnergyKwh()),
                null,
                null,
                null,
                "kWh",
                origin,
                destination,
                routingResult.candidateStations(),
                routingResult.selectedStations(),
                routingResult.selectionLimited(),
                List.of(),
                List.of(),
                List.of(),
                warnings,
                message
        );
    }

    // Retrieve primary road route from OSRM
    private OsrmRouteDTO getRoadRoute(
            RoutePointDTO source,
            RoutePointDTO destination) {

        var response = osrmService.getRoute(
                source.longitude(),
                source.latitude(),
                destination.longitude(),
                destination.latitude()
        );

        if (response == null
                || response.getRoutes() == null
                || response.getRoutes().isEmpty()
                || response.getRoutes().getFirst() == null) {

            throw new IllegalStateException(
                    "OSRM returned no road route."
            );
        }

        OsrmRouteDTO route = response.getRoutes().getFirst();

        if (!Double.isFinite(route.getDistance())
                || route.getDistance() < 0
                || !Double.isFinite(route.getDuration())
                || route.getDuration() < 0) {

            throw new IllegalStateException(
                    "Invalid OSRM route metrics."
            );
        }

        return route;
    }

    // Convert OSRM coordinates into frontend coordinates
    private List<RoutePointDTO> extractGeometry(
            OsrmRouteDTO route) {

        if (route.getGeometry() == null
                || route.getGeometry().getCoordinates() == null
                || route.getGeometry().getCoordinates().size() < 2) {

            throw new IllegalStateException(
                    "OSRM route geometry is missing or invalid."
            );
        }

        List<RoutePointDTO> points = new ArrayList<>();

        for (List<Double> coordinate :
                route.getGeometry().getCoordinates()) {

            if (coordinate == null
                    || coordinate.size() < 2
                    || coordinate.get(0) == null
                    || coordinate.get(1) == null
                    || !Double.isFinite(coordinate.get(0))
                    || !Double.isFinite(coordinate.get(1))
                    || Math.abs(coordinate.get(0)) > 180
                    || Math.abs(coordinate.get(1)) > 90) {

                throw new IllegalStateException(
                        "Invalid OSRM geometry coordinate."
                );
            }

            points.add(new RoutePointDTO(
                    coordinate.get(1),
                    coordinate.get(0)
            ));
        }

        return points;
    }

    // Combine individual leg geometries
    private void appendGeometry(
            List<RoutePointDTO> complete,
            List<RoutePointDTO> segment) {

        for (RoutePointDTO point : segment) {

            if (complete.isEmpty()
                    || !complete.getLast().equals(point)) {

                complete.add(point);
            }
        }
    }

    private BigDecimal round(BigDecimal value) {

        return value.setScale(2, RoundingMode.HALF_UP);
    }
}