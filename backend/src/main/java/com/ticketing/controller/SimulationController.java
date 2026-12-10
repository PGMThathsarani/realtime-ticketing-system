package com.ticketing.controller;

import com.ticketing.dto.LogEvent;
import com.ticketing.dto.StatusResponse;
import com.ticketing.model.Ticket;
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

    @PostMapping("/simulation/start")
    public StatusResponse start() {
        return simulationService.start();
    }

    @PostMapping("/simulation/stop")
    public StatusResponse stop() {
        return simulationService.stop();
    }

    @PostMapping("/simulation/reset")
    public StatusResponse reset() {
        return simulationService.reset();
    }

    @GetMapping("/simulation/status")
    public StatusResponse status() {
        return simulationService.getStatus();
    }

    @GetMapping("/simulation/logs")
    public List<LogEvent> logs() {
        return simulationService.getRecentLogs();
    }

    @GetMapping("/tickets/recent")
    public List<Ticket> recentSales() {
        return simulationService.getRecentSales();
    }
}
