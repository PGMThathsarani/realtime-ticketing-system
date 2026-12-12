package com.ticketing.security;

import com.ticketing.model.Role;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Put this on a controller method (or class) to require a logged-in user
 * with one of the given roles. Checked by {@link AuthInterceptor}.
 *
 * Example: {@code @RequireRole(Role.ADMIN)}
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {
    Role[] value();
}
