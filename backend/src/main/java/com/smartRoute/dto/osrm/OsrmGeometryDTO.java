package com.smartRoute.dto.osrm;

import lombok.Getter;

import java.util.List;

@Getter
public class OsrmGeometryDTO {

    private String type;
    private List<List<Double>> coordinates;

    public OsrmGeometryDTO() {}

    public void setType(String type) {
        this.type = type;
    }

    public void setCoordinates(List<List<Double>> coordinates) {
        this.coordinates = coordinates;
    }
}