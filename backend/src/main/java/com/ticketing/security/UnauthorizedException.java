package com.ticketing.security;

/** Not logged in, or the login has expired (HTTP 401). */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
