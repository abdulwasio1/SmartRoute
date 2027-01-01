
package com.smartRoute.intergrations.pakev;

import com.smartRoute.intergrations.dto.PakEvSyncResultDTO;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/sync/pakev")
public class PakEvSyncController {

    private final PakEvSyncService pakEvSyncService;

    public PakEvSyncController(PakEvSyncService pakEvSyncService) {
        this.pakEvSyncService = pakEvSyncService;
    }

    @PostMapping
    public PakEvSyncResultDTO syncChargers() {
        return pakEvSyncService.syncChargers();
    }

}
