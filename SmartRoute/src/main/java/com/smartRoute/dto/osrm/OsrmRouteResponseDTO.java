package com.smartRoute.dto.osrm;

import java.util.List;

public class OsrmRouteResponseDTO {

    private String code;
    private List<OsrmRouteDTO> routes;
    private List<OsrmWaypointDTO> waypoints;

    public OsrmRouteResponseDTO() {}

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public List<OsrmRouteDTO> getRoutes() {
        return routes;
    }

    public void setRoutes(List<OsrmRouteDTO> routes) {
        this.routes = routes;
    }

    public List<OsrmWaypointDTO> getWaypoints() {
        return waypoints;
    }

    public void setWaypoints(List<OsrmWaypointDTO> waypoints) {
        this.waypoints = waypoints;
    }
}