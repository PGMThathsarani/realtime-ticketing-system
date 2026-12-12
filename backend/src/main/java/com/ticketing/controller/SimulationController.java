package com.ticketing.controller;

import com.ticketing.dto.LogEvent;
import com.ticketing.dto.StatusResponse;
import com.ticketing.model.Role;
import com.ticketing.model.Ticket;
import com.ticketing.security.RequireRole;
import com.ticketing.service.SimulationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class SimulationController {

    private final SimulationService simulationService;

    public SimulationController(SimulationService simulationService) {
        this.simulationService = simulationService;
    }

    // ---- admin only: control the sale

    @PostMapping("/simulation/start")
    @RequireRole(Role.ADMIN)
    public StatusResponse start() {
        return simulationService.start();
    }

    @PostMapping("/simulation/stop")
    @RequireRole(Role.ADMIN)
    public StatusResponse stop() {
        return simulationService.stop();
    }

    @PostMapping("/simulation/reset")
    @RequireRole(Role.ADMIN)
    public StatusResponse reset() {
        return simulationService.reset();
    }

    // ---- any logged-in user: watch the sale

    @GetMapping("/simulation/status")
    @RequireRole({Role.ADMIN, Role.VENDOR, Role.CUSTOMER})
    public StatusResponse status() {
        return simulationService.getStatus();
    }

    @GetMapping("/simulation/logs")
    @RequireRole({Role.ADMIN, Role.VENDOR, Role.CUSTOMER})
    public List<LogEvent> logs() {
        return simulationService.getRecentLogs();
    }

    @GetMapping("/tickets/recent")
    @RequireRole({Role.ADMIN, Role.VENDOR, Role.CUSTOMER})
    public List<Ticket> recentSales() {
        return simulationService.getRecentSales();
    }
}
