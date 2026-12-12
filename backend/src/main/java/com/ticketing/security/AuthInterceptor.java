package com.ticketing.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

/**
 * Runs before every API request. If the controller method has {@link RequireRole},
 * it checks the "Authorization: Bearer &lt;token&gt;" header and the user's role.
 * The logged-in user is then available to the controller as a request attribute.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String CURRENT_USER = "currentUser";

    private final AuthService authService;

    public AuthInterceptor(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)) {
            return true; // e.g. CORS pre-flight requests
        }

        RequireRole rule = method.getMethodAnnotation(RequireRole.class);
        if (rule == null) {
            rule = method.getBeanType().getAnnotation(RequireRole.class);
        }

        String token = extractToken(request);
        authService.findSession(token).ifPresent(s -> request.setAttribute(CURRENT_USER, s));

        if (rule == null) {
            return true; // public endpoint (login, register)
        }

        AuthSession session = (AuthSession) request.getAttribute(CURRENT_USER);
        if (session == null) {
            throw new UnauthorizedException("Please log in first");
        }
        boolean allowed = Arrays.asList(rule.value()).contains(session.role());
        if (!allowed) {
            throw new ForbiddenException("Your role (" + session.role() + ") cannot do this. Needed: "
                    + Arrays.toString(rule.value()));
        }
        return true;
    }

    public static String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7).trim();
        }
        return null;
    }
}
