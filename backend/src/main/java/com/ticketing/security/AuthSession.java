package com.ticketing.security;

import com.ticketing.model.Role;

import java.time.Instant;

/** The logged-in user attached to a request after the token is checked. */
public record AuthSession(Long userId, String username, String fullName, Role role, Instant expiresAt) {

    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }
}
