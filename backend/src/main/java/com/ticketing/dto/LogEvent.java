package com.ticketing.dto;

import java.time.Instant;

/**
 * One line in the live activity feed.
 *
 * @param type  RELEASED, PURCHASED or SYSTEM
 */
public record LogEvent(Instant timestamp, String type, String message, Long ticketId) {

    public static LogEvent system(String message) {
        return new LogEvent(Instant.now(), "SYSTEM", message, null);
    }
}
