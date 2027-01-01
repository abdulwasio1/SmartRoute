
package com.smartRoute.controllers;

import com.smartRoute.intergrations.dto.PakEvResponseDTO;
import com.smartRoute.intergrations.pakev.PakEvClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/integration/pakev")
public class PakEvTestController {

    private final PakEvClient pakEvClient;

    public PakEvTestController(PakEvClient pakEvClient) {
        this.pakEvClient = pakEvClient;
    }

    @GetMapping("/test")
    public PakEvResponseDTO testConnection() {
        return pakEvClient.fetchChargers();
    }
}
