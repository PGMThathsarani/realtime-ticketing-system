package com.ticketing.security;

/** Logged in, but this role is not allowed to do this (HTTP 403). */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
