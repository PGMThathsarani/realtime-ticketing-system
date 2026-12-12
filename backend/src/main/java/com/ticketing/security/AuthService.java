package com.ticketing.security;

import com.ticketing.model.Role;
import com.ticketing.model.User;
import com.ticketing.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registers users, checks passwords and hands out login tokens.
 *
 * A token is a long random string. The frontend sends it with every request in the
 * header "Authorization: Bearer &lt;token&gt;". Tokens live in memory, so everyone is
 * logged out when the backend restarts (accounts stay saved in the database).
 */
@Service
public class AuthService {

    private static final Duration TOKEN_LIFETIME = Duration.ofHours(8);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final Map<String, AuthSession> sessions = new ConcurrentHashMap<>();

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** Creates a VENDOR or CUSTOMER account. Admin accounts cannot be created from the website. */
    public User register(String username, String password, String fullName, Role role) {
        if (role == Role.ADMIN) {
            throw new IllegalArgumentException("Admin accounts cannot be registered from the website");
        }
        String cleanUsername = username.trim();
        if (userRepository.existsByUsernameIgnoreCase(cleanUsername)) {
            throw new IllegalArgumentException("Username '" + cleanUsername + "' is already taken");
        }
        User user = new User(cleanUsername, fullName.trim(), PasswordHasher.hash(password), role);
        return userRepository.save(user);
    }

    /** Checks the password and returns a new token for this user. */
    public LoginResult login(String username, String password) {
        User user = userRepository.findByUsernameIgnoreCase(username.trim())
                .filter(u -> PasswordHasher.matches(password, u.getPasswordHash()))
                .orElseThrow(() -> new UnauthorizedException("Wrong username or password"));

        String token = newToken();
        AuthSession session = new AuthSession(user.getId(), user.getUsername(), user.getFullName(),
                user.getRole(), Instant.now().plus(TOKEN_LIFETIME));
        sessions.put(token, session);
        return new LoginResult(token, user);
    }

    public void logout(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }

    /** Finds the logged-in user for a token, if it exists and has not expired. */
    public Optional<AuthSession> findSession(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        AuthSession session = sessions.get(token);
        if (session == null) {
            return Optional.empty();
        }
        if (session.isExpired()) {
            sessions.remove(token);
            return Optional.empty();
        }
        return Optional.of(session);
    }

    /** Creates the first admin account if none exists yet. */
    public boolean createAdminIfMissing(String username, String password) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            return false;
        }
        userRepository.save(new User(username, "Administrator", PasswordHasher.hash(password), Role.ADMIN));
        return true;
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public record LoginResult(String token, User user) {
    }
}
