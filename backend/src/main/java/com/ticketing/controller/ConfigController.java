package com.ticketing.controller;

import com.ticketing.model.SystemConfig;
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

    @GetMapping
    public SystemConfig getConfig() {
        return simulationService.getConfig();
    }

    @PutMapping
    public SystemConfig updateConfig(@Valid @RequestBody SystemConfig config) {
        return simulationService.updateConfig(config);
    }
}
