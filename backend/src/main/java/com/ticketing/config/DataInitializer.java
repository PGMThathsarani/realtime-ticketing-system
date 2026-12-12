package com.ticketing.config;

import com.ticketing.security.AuthService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Creates the first admin account when the app starts (only if there is no admin yet).
 * Change the password in application.properties (app.admin.password) before deploying.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final AuthService authService;

    @Value("${app.admin.username:admin}")
    private String adminUsername;

    @Value("${app.admin.password:admin123}")
    private String adminPassword;

    public DataInitializer(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public void run(String... args) {
        if (authService.createAdminIfMissing(adminUsername, adminPassword)) {
            log.info("Created admin account '{}'. Change its password before deploying!", adminUsername);
        }
    }
}
