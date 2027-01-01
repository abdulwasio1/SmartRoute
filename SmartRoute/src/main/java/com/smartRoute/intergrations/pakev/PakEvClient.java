package com.smartRoute.intergrations.pakev;

import com.smartRoute.Exceptions.ExternalServiceException;
import com.smartRoute.intergrations.dto.PakEvResponseDTO;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;

@Component
public class PakEvClient {

    private final RestClient restClient;

    public PakEvClient() {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        var factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(20));
        restClient = RestClient.builder().baseUrl("https://pakev.pk")
                .requestFactory(factory)
                .defaultHeader("Accept-Encoding", "identity")
                .build();
    }

    public PakEvResponseDTO fetchChargers() {
        try {
            return restClient.get()
                    .uri("/api/v1/chargers?limit=500&offset=0")
                    .retrieve()
                    .body(PakEvResponseDTO.class);
        } catch (RestClientException ex) {
            throw new ExternalServiceException("Could not load the PakEV directory. Try again later.", ex);
        }
    }
}
