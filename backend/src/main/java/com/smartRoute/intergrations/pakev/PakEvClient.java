
package com.smartRoute.intergrations.pakev;

import com.smartRoute.intergrations.dto.*;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class PakEvClient {

    private final RestClient restClient;

    public PakEvClient() {

        this.restClient = RestClient.builder()
                .baseUrl("https://pakev.pk")
                .build();
    }

    public PakEvResponseDTO fetchChargers() {

        return restClient.get()
                .uri("/api/v1/chargers?limit=500&offset=0")
                .retrieve()
                .body(PakEvResponseDTO.class);
    }
}
