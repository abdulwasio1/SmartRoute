package com.smartRoute.services;

import com.smartRoute.Algorithums.*;
import com.smartRoute.dto.osrm.OsrmTableResponseDTO;
import com.smartRoute.dto.route.RouteCalculationRequestDTO;
import com.smartRoute.entity.*;
import com.smartRoute.repository.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChargerAnalysisServiceTest {
    private final OsrmService osrm = mock(OsrmService.class);
    private final StationRepository repo = mock(StationRepository.class);
    private final vehicleRepo cars = mock(vehicleRepo.class);
    private final ChargerAnalysisService service =
            new ChargerAnalysisService(osrm,new StationFilteringService(),repo,cars);

    private ChargerAnalysisService.Input input(int count, int reserve) {
        var car = new vehicle();
        car.setType(vehicleType.EV);
        car.setBatteryCapacityKwh(BigDecimal.TEN);
        car.setEnergyConsumptionKwhPerKm(new BigDecimal("0.1"));
        when(cars.findById(1)).thenReturn(Optional.of(car));
        var stations = new ArrayList<Station>();
        for (long n=count; n>0; n--) {
            var s = new Station();
            s.setId(n);
            s.setName("Site "+n);
            s.setType("public");
            s.setPowerKw(BigDecimal.TEN);
            s.setLatitude(27+n/100.0);
            s.setLongitude(68.0);
            stations.add(s);
        }
        when(repo.findAll()).thenReturn(stations);
        var q = new RouteCalculationRequestDTO(1,BigDecimal.valueOf(50),BigDecimal.valueOf(27),
                BigDecimal.valueOf(68),BigDecimal.valueOf(28),BigDecimal.valueOf(68),
                BigDecimal.TEN,true,List.of(),reserve);
        return new ChargerAnalysisService.Input(q,List.of(List.of(68d,27d),List.of(68d,28d)));
    }
    private OsrmTableResponseDTO table(Double... distances) {
        var t = new OsrmTableResponseDTO();
        int n=distances.length+2;
        List<List<Double>> rows = new ArrayList<>();
        for (int i=0;i<n;i++) rows.add(new ArrayList<>(Collections.nCopies(n,100000.0)));
        for (int i=0;i<distances.length;i++) rows.getFirst().set(i+2,distances[i]);
        t.setDistances(rows);
        t.setDurations(rows);
        return t;
    }
    @Test void usesProgressForLastAndRoadDistanceForBattery() {
        when(osrm.getTable(anyList())).thenReturn(table(50000d,30000d,50000.01,null));
        var result = service.analyze(input(4,0));
        assertEquals(2L,result.lastId());
        assertEquals("IN",result.stations().getFirst().reach());
        var second=result.stations().get(1);
        assertEquals(20,second.arrivalPercent().doubleValue());
        assertEquals(48,second.idealMinutes().doubleValue());
        assertEquals(30,second.detourKm());
        assertEquals("OUT",result.stations().get(2).reach());
        assertEquals("NO_ROAD",result.stations().get(3).reach());
    }
    @Test void honorsReserveWithoutRoundingUp() {
        when(osrm.getTable(anyList())).thenReturn(table(40000d,40000.1));
        var result = service.analyze(input(2,10));
        assertEquals(1L,result.lastId());
        assertEquals("RESERVE",result.stations().getLast().reach());
    }
    @Test void failedSecondBatchLeavesAllCandidatesVisible() {
        Double[] ds=new Double[18];
        Arrays.fill(ds,12000d);
        when(osrm.getTable(anyList())).thenReturn(table(ds)).thenThrow(new IllegalStateException());
        var result=service.analyze(input(19,0));
        assertEquals(19,result.stations().size());
        assertTrue(result.incomplete());
        assertEquals("UNKNOWN",result.stations().getLast().reach());
        verify(osrm,times(2)).getTable(anyList());
    }
    @Test void reserveAppliesAtDestination() {
        var a = new GraphNode("START",27,68,NodeType.START,null);
        var b = new GraphNode("DESTINATION",28,68,NodeType.DESTINATION,null);
        var g = new Graph();
        g.addEdge(a,b,45000,123);
        var d = new EnergyAwareDijkstra();
        assertTrue(d.findRoute(g,a,b,BigDecimal.TEN,new BigDecimal("0.1"),BigDecimal.valueOf(50),
                true,new BigDecimal("0.5")).journeyPossible());
        assertFalse(d.findRoute(g,a,b,BigDecimal.TEN,new BigDecimal("0.1"),BigDecimal.valueOf(50),
                true,BigDecimal.ONE).journeyPossible());
    }
}