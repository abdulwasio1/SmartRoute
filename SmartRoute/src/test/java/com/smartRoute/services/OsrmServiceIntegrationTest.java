package com.smartRoute.services;

import com.smartRoute.Exceptions.ExternalServiceException;
import com.smartRoute.dto.osrm.OsrmRouteResponseDTO;
import com.smartRoute.intergrations.OsrmConfig;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OsrmServiceIntegrationTest {

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "liveOsrm", matches = "true")
    void shouldFetchRouteFromOsrm() {

        RestClient restClient = RestClient.builder()
                .baseUrl("https://router.project-osrm.org")
                .defaultHeader("Accept-Encoding", "identity")
                .build();

        OsrmService osrmService = new OsrmService(restClient);

        OsrmRouteResponseDTO response = osrmService.getRoute(
                68.52059772420891,
                27.35599509059657,
                68.53478124553492,
                27.347318582642437
        );

        assertNotNull(response);
        assertEquals("Ok", response.getCode());

        assertNotNull(response.getRoutes());
        assertFalse(response.getRoutes().isEmpty());

        assertTrue(response.getRoutes().get(0).getDistance() > 0);
        assertTrue(response.getRoutes().get(0).getDuration() > 0);

        assertNotNull(response.getRoutes().get(0).getGeometry());
        assertNotNull(response.getRoutes().get(0).getGeometry().getCoordinates());

        assertNotNull(response.getWaypoints());

        System.out.println("OSRM Status: " + response.getCode());
        System.out.println("Routes returned: " + response.getRoutes().size());

        System.out.println("Distance (meters): "
                + response.getRoutes().get(0).getDistance());

        System.out.println("Duration (seconds): "
                + response.getRoutes().get(0).getDuration());

        System.out.println("Coordinate points: "
                + response.getRoutes().get(0)
                .getGeometry().getCoordinates().size());
    }

    @Test
    void shouldRejectInvalidLongitude() {

        RestClient restClient = RestClient.builder()
                .baseUrl("https://router.project-osrm.org")
                .defaultHeader("Accept-Encoding", "identity")
                .build();

        OsrmService osrmService = new OsrmService(restClient);

        assertThrows(
                IllegalArgumentException.class,
                () -> osrmService.getRoute(
                        250, 27.35,
                        68.53, 27.34
                )
        );
    }

    @Test
    void shouldRejectInvalidLatitude() {

        RestClient restClient = RestClient.builder()
                .baseUrl("https://router.project-osrm.org")
                .defaultHeader("Accept-Encoding", "identity")
                .build();

        OsrmService osrmService = new OsrmService(restClient);

        assertThrows(
                IllegalArgumentException.class,
                () -> osrmService.getRoute(
                        68.52, 120,
                        68.53, 27.34
                )
        );
    }


    @Test
    void shouldRejectNoRouteResponse() {

        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://router.project-osrm.org")
                .defaultHeader("Accept-Encoding", "identity");

        MockRestServiceServer mockServer =
                MockRestServiceServer.bindTo(builder).build();

        OsrmService osrmService = new OsrmService(builder.build());

        mockServer.expect(requestTo(
                        "https://router.project-osrm.org/route/v1/driving/68.52,27.35;68.53,27.34?alternatives=true&overview=full&geometries=geojson"
                ))
                .andRespond(withSuccess(
                        """
                        {
                          "code": "NoRoute",
                          "message": "No route found",
                          "routes": [],
                          "waypoints": []
                        }
                        """,
                        MediaType.APPLICATION_JSON
                ));

        assertThrows(
                IllegalStateException.class,
                () -> osrmService.getRoute(
                        68.52, 27.35,
                        68.53, 27.34
                )
        );

        mockServer.verify();
    }


    @Test
    void shouldHandleNetworkFailure() {

        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://router.project-osrm.org");

        MockRestServiceServer mockServer =
                MockRestServiceServer.bindTo(builder).build();

        RestClient restClient = builder.build();

        OsrmService osrmService = new OsrmService(restClient);

        mockServer.expect(requestTo(
                        "https://router.project-osrm.org/route/v1/driving/68.52059772420891,27.35599509059657;68.53478124553492,27.347318582642437?alternatives=true&overview=full&geometries=geojson"
                ))
                .andRespond(request -> {
                    throw new ResourceAccessException("Connection failed");
                });

        assertThrows(
                ExternalServiceException.class,
                () -> osrmService.getRoute(
                        68.52059772420891,
                        27.35599509059657,
                        68.53478124553492,
                        27.347318582642437
                )
        );

        mockServer.verify();
    }


    @Test
    void shouldHandleReadTimeout() throws Exception {

        // Start a local HTTP server
        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0
        );

        server.createContext("/route/v1/driving/", exchange -> {

            try {
                // Simulate a slow OSRM response
                Thread.sleep(2000);

                byte[] response = """
                    {
                        "code": "Ok",
                        "routes": [],
                        "waypoints": []
                    }
                    """.getBytes();

                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);

            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();

            } finally {
                exchange.close();
            }
        });

        server.start();

        try {
            // Configure a short timeout for this test only
            HttpClient httpClient = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(2))
                    .build();

            JdkClientHttpRequestFactory factory =
                    new JdkClientHttpRequestFactory(httpClient);

            factory.setReadTimeout(Duration.ofMillis(500));

            RestClient restClient = RestClient.builder()
                    .baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
                    .requestFactory(factory)
                    .build();

            OsrmService osrmService = new OsrmService(restClient);

            // The server takes 2 seconds, but the client waits only 500 ms
            assertThrows(
                    ExternalServiceException.class,
                    () -> osrmService.getRoute(
                            68.52059772420891,
                            27.35599509059657,
                            68.53478124553492,
                            27.347318582642437
                    )
            );

        } finally {
            server.stop(0);
        }
    }



    @Test
    void shouldConfigureConnectionTimeout() {

        OsrmConfig config = new OsrmConfig();

        HttpClient httpClient = config.osrmHttpClient();

        assertEquals(
                Duration.ofSeconds(5),
                httpClient.connectTimeout().orElseThrow()
        );
    }



}
