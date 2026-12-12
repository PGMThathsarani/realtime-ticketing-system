package com.ticketing.controller;

import com.ticketing.model.Role;
import com.ticketing.model.SystemConfig;
import com.ticketing.security.RequireRole;
import com.ticketing.service.SimulationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/config")
public class ConfigController {

    private final SimulationService simulationService;

    public ConfigController(SimulationService simulationService) {
        this.simulationService = simulationService;
    }

    /** Any logged-in user can see the settings. */
    @GetMapping
    @RequireRole({Role.ADMIN, Role.VENDOR, Role.CUSTOMER})
    public SystemConfig getConfig() {
        return simulationService.getConfig();
    }

    /** Only the admin can change them. */
    @PutMapping
    @RequireRole(Role.ADMIN)
    public SystemConfig updateConfig(@Valid @RequestBody SystemConfig config) {
        return simulationService.updateConfig(config);
    }
}
