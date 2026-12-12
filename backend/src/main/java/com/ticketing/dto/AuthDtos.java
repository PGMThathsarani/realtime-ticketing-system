package com.ticketing.dto;

import com.ticketing.model.Role;
import com.ticketing.model.User;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Request and response bodies for login and registration. */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Size(min = 3, max = 30)
            @Pattern(regexp = "^[A-Za-z0-9_.]+$", message = "may only contain letters, numbers, _ and .")
            String username,
            @NotBlank @Size(min = 6, max = 100) String password,
            @NotBlank @Size(max = 80) String fullName,
            @NotNull Role role
    ) {
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {
    }

    /** Safe view of a user: never includes the password hash. */
    public record UserView(Long id, String username, String fullName, Role role, Instant createdAt) {
        public static UserView from(User user) {
            return new UserView(user.getId(), user.getUsername(), user.getFullName(),
                    user.getRole(), user.getCreatedAt());
        }
    }

    public record AuthResponse(String token, UserView user) {
    }
}
