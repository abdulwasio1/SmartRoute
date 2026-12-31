package com.smartRoute.dto.osrm;

import lombok.Getter;

@Getter
public class OsrmRouteDTO {

    private double distance;
    private double duration;
    private OsrmGeometryDTO geometry;

    public OsrmRouteDTO() {}

    public void setDistance(double distance) {
        this.distance = distance;
    }

    public void setDuration(double duration) {
        this.duration = duration;
    }

    public void setGeometry(OsrmGeometryDTO geometry) {
        this.geometry = geometry;
    }
}