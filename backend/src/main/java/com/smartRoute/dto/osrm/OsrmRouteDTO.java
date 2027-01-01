package com.smartRoute.dto.osrm;

import lombok.Getter;

@Getter
public class OsrmRouteDTO {

    private double distance = Double.NaN;
    private double duration = Double.NaN;
    private OsrmGeometryDTO geometry;

    public OsrmRouteDTO() {}

    public void setDistance(Number distance) {
        this.distance = distance == null ? Double.NaN : distance.doubleValue();
    }

    public void setDuration(Number duration) {
        this.duration = duration == null ? Double.NaN : duration.doubleValue();
    }

    public void setGeometry(OsrmGeometryDTO geometry) {
        this.geometry = geometry;
    }
}