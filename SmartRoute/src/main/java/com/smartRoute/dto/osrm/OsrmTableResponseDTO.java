
package com.smartRoute.dto.osrm;

import java.util.List;

public class OsrmTableResponseDTO {

    private String code;

    private List<List<Double>> distances;

    private List<List<Double>> durations;

    public OsrmTableResponseDTO() {
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public List<List<Double>> getDistances() {
        return distances;
    }

    public void setDistances(List<List<Double>> distances) {
        this.distances = distances;
    }

    public List<List<Double>> getDurations() {
        return durations;
    }

    public void setDurations(List<List<Double>> durations) {
        this.durations = durations;
    }
}
