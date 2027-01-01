package com.smartRoute.dto.osrm;

import java.util.List;

public class OsrmWaypointDTO {

    private List<Double> location;
    private String name;
    private double distance;

    public OsrmWaypointDTO() {}

    public List<Double> getLocation() {
        return location;
    }

    public void setLocation(List<Double> location) {
        this.location = location;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public double getDistance() {
        return distance;
    }

    public void setDistance(double distance) {
        this.distance = distance;
    }
}