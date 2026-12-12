package com.ticketing.dto;

import java.util.Map;

/**
 * Live state of the system, pushed to the dashboard over WebSocket and
 * also available from GET /api/simulation/status.
 */
public record StatusResponse(
        String state,
        String eventName,
        int totalTickets,
        int maxTicketCapacity,
        int available,
        int released,
        int sold,
        int remainingToRelease,
        int peakPoolSize,
        int vendorCount,
        int customerCount,
        long elapsedMs,
        Map<String, Integer> purchasesByCustomer,
        Map<String, Integer> releasesByVendor
) {
}
