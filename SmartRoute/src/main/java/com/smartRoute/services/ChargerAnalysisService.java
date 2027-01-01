package com.smartRoute.services;

import com.smartRoute.Exceptions.ExternalServiceException;
import com.smartRoute.dto.osrm.OsrmGeometryDTO;
import com.smartRoute.dto.route.RouteCalculationRequestDTO;
import com.smartRoute.entity.vehicleType;
import com.smartRoute.repository.StationRepository;
import com.smartRoute.repository.vehicleRepo;
import com.smartRoute.services.StationFilteringService.Match;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.*;

@Service
public class ChargerAnalysisService {
    private static final int BATCH = OsrmService.TABLE_LIMIT - 2;
    private final OsrmService roads;
    private final StationFilteringService filtering;
    private final StationRepository stations;
    private final vehicleRepo vehicles;

    public ChargerAnalysisService(OsrmService roads, StationFilteringService filtering,
                                  StationRepository stations, vehicleRepo vehicles) {
        this.roads = roads;
        this.filtering = filtering;
        this.stations = stations;
        this.vehicles = vehicles;
    }

    // Geometry is used for display analysis only. Manual routing rebuilds and checks every leg.
    public record Input(@Valid @NotNull RouteCalculationRequestDTO trip,
                        @NotNull @Size(max=150000) List<@NotNull @Size(min=2,max=2) List<Double>> coordinates) {}
    public record Option(long id, String name, String city, double latitude, double longitude,
                         BigDecimal powerKw, String status, double progressKm, double offsetKm,
                         String reach, Double roadKm, Double minutes, Double detourKm,
                         BigDecimal requiredKwh, BigDecimal arrivalKwh, BigDecimal arrivalPercent,
                         BigDecimal chargeKwh, BigDecimal idealMinutes) {}
    public record Analysis(List<Option> stations, Long lastId, boolean incomplete,
                           List<List<Double>> fallbackGeometry, Double fallbackKm) {}

    public Analysis analyze(Input input) {
        var q = input.trip();
        var v = vehicles.findById(q.vehicleId()).orElseThrow(() -> new EntityNotFoundException("Vehicle missing"));
        BigDecimal capacity = v.getBatteryCapacityKwh(), rate = v.getEnergyConsumptionKwhPerKm();
        if (!vehicleType.isElectric(v.getType()) || capacity == null || capacity.signum() <= 0
                || rate == null || rate.signum() <= 0)
            throw new IllegalArgumentException("Choose an EV with positive capacity and consumption.");
        var initial = capacity.multiply(q.currentEnergyPercentage()).movePointLeft(2);
        var reserve = capacity.multiply(BigDecimal.valueOf(q.reserve(), 2));
        double[] from = {q.startLongitude().doubleValue(), q.startLatitude().doubleValue()};
        double[] to = {q.destinationLongitude().doubleValue(), q.destinationLatitude().doubleValue()};
        var line = new OsrmGeometryDTO();
        line.setCoordinates(input.coordinates());
        Double fallbackKm = null;
        if (input.coordinates().isEmpty()) {
            var direct = roads.getRoute(from[0], from[1], to[0], to[1]).getRoutes().getFirst();
            line = direct.getGeometry();
            fallbackKm = direct.getDistance() / 1000;
        }
        var eligible = stations.findAll().stream().filter(EvGraphService::eligible)
                .filter(s -> !q.pins().contains(s.getId())).toList();
        var matches = filtering.locateStations(eligible, line, q.effectiveRadiusKm()).matches().stream()
                .sorted(Comparator.comparingDouble(Match::progressKm).thenComparingDouble(Match::distanceKm)
                        .thenComparing(m -> m.station().getId())).toList();
        List<Option> rows = new ArrayList<>();
        Option last = null;
        boolean incomplete = false;
        for (int first=0; first<matches.size(); first+=BATCH) {
            var batch = matches.subList(first, Math.min(first+BATCH, matches.size()));
            List<double[]> points = new ArrayList<>();
            points.add(from);
            points.add(to);
            for (var m : batch) points.add(new double[]{m.station().getLongitude(),m.station().getLatitude()});
            List<List<Double>> distances = null, times = null;
            try {
                var table = roads.getTable(points);
                if (table != null && valid(table.getDistances(),points.size()) && valid(table.getDurations(),points.size())) {
                    distances = table.getDistances();
                    times = table.getDurations();
                }
            } catch (ExternalServiceException | IllegalStateException unavailable) {
                // A failed batch must never be presented as proof a charger cannot be reached.
            }
            for (int i=0; i<batch.size(); i++) {
                var m = batch.get(i);
                var s = m.station();
                int col = i+2;
                Double meters = distances == null ? null : distances.getFirst().get(col);
                Double seconds = times == null ? null : times.getFirst().get(col);
                String reach = "UNKNOWN";
                Double km = null, minutes = null, detour = null;
                BigDecimal required = null, arrival = null, percent = null, charge = null, ideal = null;
                if (meters != null && seconds != null) {
                    var distance = BigDecimal.valueOf(meters).movePointLeft(3);
                    km = distance.doubleValue();
                    minutes = seconds / 60;
                    var via = distances.get(col).get(1);
                    var direct = distances.getFirst().get(1);
                    if (via != null && direct != null) detour = (meters+via-direct)/1000;
                    required = rate.multiply(distance);
                    var left = initial.subtract(required);
                    reach = left.signum() < 0 ? "OUT" : left.compareTo(reserve)<0 ? "RESERVE" : "IN";
                    if (left.signum() >= 0) {
                        arrival = left;
                        percent = left.movePointRight(2).divide(capacity, MathContext.DECIMAL64);
                        charge = capacity.subtract(left);
                        if (s.getPowerKw()!=null && s.getPowerKw().signum()>0)
                            ideal = charge.multiply(BigDecimal.valueOf(60)).divide(s.getPowerKw(), MathContext.DECIMAL64);
                    }
                } else if (distances != null && meters == null && seconds == null) reach = "NO_ROAD";
                else incomplete = true;
                var row = new Option(s.getId(),s.getName(),s.getCity(),s.getLatitude(),s.getLongitude(),
                        s.getPowerKw(),s.getStatus(),m.progressKm(),m.distanceKm(),reach,km,minutes,
                        detour,required,arrival,percent,charge,ideal);
                rows.add(row);
                if (reach.equals("IN") && (last == null || row.progressKm()>last.progressKm())) last = row;
            }
        }
        return new Analysis(rows,last == null ? null : last.id(),incomplete,
                fallbackKm == null ? List.of() : line.getCoordinates(),fallbackKm);
    }

    private static boolean valid(List<List<Double>> matrix, int n) {
        return matrix != null && matrix.size()==n && matrix.stream().allMatch(row ->
                row != null && row.size()==n && row.stream().allMatch(x -> x==null || Double.isFinite(x) && x>=0));
    }
}