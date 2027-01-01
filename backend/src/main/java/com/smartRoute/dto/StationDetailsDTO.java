package com.smartRoute.dto;

import java.time.LocalDateTime;
import java.util.List;

public record StationDetailsDTO(
        List<String> connectors,
        List<String> payments,
        String hours,
        boolean open24h,
        String currency,
        String per,
        LocalDateTime lastSyncedAt
) {}
