package com.ticketing.model;

/** What a user is allowed to do. */
public enum Role {
    /** Configures the system and starts / stops ticket sales. */
    ADMIN,
    /** Producer: releases tickets into the pool. */
    VENDOR,
    /** Consumer: buys tickets from the pool. */
    CUSTOMER
}
