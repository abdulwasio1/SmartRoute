package com.smartRoute;

import com.smartRoute.entity.Station;
import com.smartRoute.entity.StationPaymentOption;
import com.smartRoute.repository.StationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:context;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "server.address=127.0.0.1"
})
class BackendApplicationTests {
    @Value("${local.server.port}") int port;
    @Autowired StationRepository stations;
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient client = HttpClient.newHttpClient();

    private HttpResponse<String> send(String path, String method, String data) throws Exception {
        var uri = URI.create("http://127.0.0.1:" + port + path);
        var body = data == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(data);
        var request = HttpRequest.newBuilder(uri).header("Content-Type", "application/json")
                .method(method, body).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void servesThePlannerAndMapScripts() throws Exception {
        var home = send("/", "GET", null);
        assertEquals(200, home.statusCode());
        assertTrue(home.body().contains("js/app.js"));
        assertEquals(200, send("/js/map.js", "GET", null).statusCode());
        assertEquals(200, send("/assets/icons.svg", "GET", null).statusCode());
    }

    @Test
    void keepsVehicleSpecificationsConsistentOnUpdate() throws Exception {
        var created = send("/api/vehicle", "POST", """
            {"name":"Test EV","type":"ELECTRIC","batteryCapacityKwh":69.9,"energyConsumptionKwhPerKm":0.177}
            """);
        assertEquals(201, created.statusCode());
        var result = json.readTree(created.body());
        assertEquals("EV", result.get("type").asString());
        int id = result.get("id").asInt();
        var invalid = send("/api/vehicle/" + id, "PUT", """
            {"name":"Test EV","type":"EV","fuelTankCapacityLitres":20}
            """);
        assertEquals(400, invalid.statusCode());
        var energy = send("/api/energy/calculate", "POST", """
            {"vehicleId":%d,"distanceKm":100,"currentEnergyPercentage":60}
            """.formatted(id));
        assertEquals(200, energy.statusCode());
        var body = json.readTree(energy.body());
        assertEquals(17.7, body.get("requiredEnergy").asDouble(), 0.0001);
        assertEquals(41.94, body.get("availableEnergy").asDouble(), 0.0001);
        assertEquals(204, send("/api/vehicle/" + id, "DELETE", null).statusCode());
        assertEquals(404, send("/api/vehicle/" + id, "GET", null).statusCode());
    }

    @Test
    void rejectsMalformedJsonAndBadRadiusBeforeRouting() throws Exception {
        var malformed = send("/api/routes/calculate", "POST", "{bad");
        assertEquals(400, malformed.statusCode());
        assertTrue(json.readTree(malformed.body()).has("message"));
        var badRadius = send("/api/routes/calculate", "POST", """
            {"vehicleId":1,"currentEnergyPercentage":60,"startLatitude":27.7052,
             "startLongitude":68.8574,"destinationLatitude":24.8607,
             "destinationLongitude":67.0011,"radiusKm":31,"preferFewestStops":true}
            """);
        assertEquals(400, badRadius.statusCode());
        assertTrue(badRadius.body().contains("radiusKm"));
    }

    @Test
    void rejectsStationValuesThatWouldOverflowDatabaseColumns() throws Exception {
        var invalid = send("/api/stations", "POST", """
            {"name":"Test charger","type":"public","city":"Sukkur","address":"Test address",
             "latitude":27.7052,"longitude":68.8574,"powerKw":1234567}
            """);
        assertEquals(400, invalid.statusCode());
        assertTrue(invalid.body().contains("powerKw"));
    }

    @Test
    void readsStationCollectionsWithOpenInViewDisabled() throws Exception {
        var station = new Station();
        station.setName("Test");
        station.setCity("Karachi");
        station.setAddress("Test address");
        station.setType("public");
        station.setLatitude(24.86);
        station.setLongitude(67.0);
        var hours = new com.smartRoute.entity.StationHours();
        hours.setFrom("09:00");
        hours.setTo("17:00");
        station.setHours(hours);
        station.getConnectors().add("CCS2");
        var payment = new StationPaymentOption();
        payment.setId("cash");
        payment.setLabel("Cash");
        station.getPaymentOptions().add(payment);
        var id = stations.save(station).getId();
        var details = send("/api/stations/" + id + "/details", "GET", null);
        assertEquals(200, details.statusCode());
        var body = json.readTree(details.body());
        assertEquals("CCS2", body.get("connectors").get(0).asString());
        assertEquals("Cash", body.get("payments").get(0).asString());
        assertEquals("09:00 – 17:00", body.get("hours").asString());
        stations.deleteById(id);
    }
}
