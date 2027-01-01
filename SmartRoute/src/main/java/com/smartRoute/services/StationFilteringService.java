package com.smartRoute.services;

import com.smartRoute.dto.osrm.OsrmGeometryDTO;
import com.smartRoute.entity.Station;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class StationFilteringService {

    private static final double EARTH_RADIUS_KM = 6371.0088;
    private static final double MIN_RADIUS_KM = 1.0;
    private static final double MAX_RADIUS_KM = 30.0;

    // Distances here describe the route shape. OSRM Table supplies driving distances.
    record Match(Station station, double distanceKm, double progressKm) {}
    record Corridor(List<Match> matches, double lengthKm) {}

    private record Point(double latitude, double longitude) {}
    private record Segment(Point start, Point end, double startKm, double lengthKm,
                           double bearing) {}

    /** Preserve input order for callers that only need the matching stations. */
    public List<Station> filterStations(
            List<Station> stations, OsrmGeometryDTO routeGeometry, double radiusKm) {
        return locateStations(stations, routeGeometry, radiusKm).matches().stream()
                .map(Match::station)
                .toList();
    }

    /** Compute the nearest position along the route once per station for graph selection. */
    Corridor locateStations(List<Station> stations, OsrmGeometryDTO geometry, double radiusKm) {
        if (stations == null) {
            throw new IllegalArgumentException("Station list cannot be null.");
        }
        validateRadius(radiusKm);
        List<Segment> segments = prepareSegments(geometry);
        List<Match> matches = new ArrayList<>();

        for (Station station : stations) {
            if (station == null || !valid(station.getLatitude(), 90)
                    || !valid(station.getLongitude(), 180)) {
                continue;
            }

            Point point = new Point(station.getLatitude(), station.getLongitude());
            Match nearest = null;
            for (Segment segment : segments) {
                double limit = nearest == null ? radiusKm : nearest.distanceKm();
                Match match = project(station, point, segment, limit);
                if (match != null && (nearest == null || match.distanceKm() < nearest.distanceKm())) {
                    nearest = match;
                }
            }
            if (nearest != null) {
                matches.add(nearest);
            }
        }

        Segment last = segments.getLast();
        return new Corridor(List.copyOf(matches), last.startKm() + last.lengthKm());
    }

    static void validateRadius(double radiusKm) {
        if (!Double.isFinite(radiusKm) || radiusKm < MIN_RADIUS_KM || radiusKm > MAX_RADIUS_KM) {
            throw new IllegalArgumentException("Station search radius must be between 1 and 30 km.");
        }
    }

    private static boolean valid(Double value, double bound) {
        return value != null && Double.isFinite(value) && Math.abs(value) <= bound;
    }

    // OSRM uses [longitude, latitude]. Precompute segment lengths and bearings once.
    private List<Segment> prepareSegments(OsrmGeometryDTO geometry) {
        if (geometry == null || geometry.getCoordinates() == null
                || geometry.getCoordinates().size() < 2
                || (geometry.getType() != null && !"LineString".equals(geometry.getType()))) {
            throw new IllegalArgumentException("A route line with at least two coordinates is required.");
        }

        List<Segment> segments = new ArrayList<>(geometry.getCoordinates().size() - 1);
        Point previous = null;
        double progress = 0;
        for (List<Double> pair : geometry.getCoordinates()) {
            if (pair == null || pair.size() < 2 || !valid(pair.get(0), 180) || !valid(pair.get(1), 90)) {
                throw new IllegalArgumentException("Invalid coordinate in route geometry.");
            }
            Point current = new Point(pair.get(1), pair.get(0));
            if (previous != null) {
                double length = distance(previous, current);
                segments.add(new Segment(previous, current, progress, length, bearing(previous, current)));
                progress += length;
            }
            previous = current;
        }
        return segments;
    }

    // Clamp the projection to this segment, including the case of repeated GPS points.
    private Match project(Station station, Point point, Segment segment, double limitKm) {
        Point start = segment.start();
        double length = segment.lengthKm();

        // Latitude separation is a lower bound on distance to the start.
        // Even travelling the whole segment cannot close a larger gap.
        double northSouthKm = EARTH_RADIUS_KM * Math.toRadians(Math.abs(point.latitude() - start.latitude()));
        if (northSouthKm > length + limitKm) {
            return null;
        }
        double fromStart = distance(start, point);
        if (fromStart > length + limitKm) {
            return null;
        }

        double along = 0;
        double offset = fromStart;
        if (length > 0) {
            double angle = fromStart / EARTH_RADIUS_KM;
            double difference = bearing(start, point) - segment.bearing();
            double projected = EARTH_RADIUS_KM * Math.atan2(
                    Math.sin(angle) * Math.cos(difference), Math.cos(angle));

            if (projected >= length) {
                along = length;
                offset = distance(segment.end(), point);
            } else if (projected > 0) {
                along = projected;
                double cross = Math.sin(angle) * Math.sin(difference);
                offset = EARTH_RADIUS_KM * Math.asin(Math.min(1.0, Math.abs(cross)));
            }
        }
        return offset <= limitKm ? new Match(station, offset, segment.startKm() + along) : null;
    }

    private double distance(Point a, Point b) {
        double lat = Math.toRadians(b.latitude() - a.latitude());
        double lon = Math.toRadians(b.longitude() - a.longitude());
        double h = Math.pow(Math.sin(lat / 2), 2)
                + Math.cos(Math.toRadians(a.latitude())) * Math.cos(Math.toRadians(b.latitude()))
                * Math.pow(Math.sin(lon / 2), 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.min(1.0, Math.sqrt(h)));
    }

    private double bearing(Point a, Point b) {
        double lat1 = Math.toRadians(a.latitude());
        double lat2 = Math.toRadians(b.latitude());
        double lon = Math.toRadians(b.longitude() - a.longitude());
        return Math.atan2(Math.sin(lon) * Math.cos(lat2),
                Math.cos(lat1) * Math.sin(lat2) - Math.sin(lat1) * Math.cos(lat2) * Math.cos(lon));
    }
}
