package com.ticketing.controller;

import com.ticketing.dto.AuthDtos.AuthResponse;
import com.ticketing.dto.AuthDtos.LoginRequest;
import com.ticketing.dto.AuthDtos.RegisterRequest;
import com.ticketing.dto.AuthDtos.UserView;
import com.ticketing.model.Role;
import com.ticketing.model.User;
import com.ticketing.security.AuthInterceptor;
import com.ticketing.security.AuthService;
import com.ticketing.security.AuthSession;
import com.ticketing.security.RequireRole;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Register, log in, log out, and "who am I". */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** Creates a VENDOR or CUSTOMER account and logs the new user in straight away. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request.username(), request.password(), request.fullName(), request.role());
        AuthService.LoginResult result = authService.login(request.username(), request.password());
        return new AuthResponse(result.token(), UserView.from(result.user()));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        AuthService.LoginResult result = authService.login(request.username(), request.password());
        return new AuthResponse(result.token(), UserView.from(result.user()));
    }

    @PostMapping("/logout")
    public Map<String, String> logout(HttpServletRequest request) {
        authService.logout(AuthInterceptor.extractToken(request));
        return Map.of("message", "Logged out");
    }

    @GetMapping("/me")
    @RequireRole({Role.ADMIN, Role.VENDOR, Role.CUSTOMER})
    public AuthSession me(@RequestAttribute(AuthInterceptor.CURRENT_USER) AuthSession user) {
        return user;
    }
}
