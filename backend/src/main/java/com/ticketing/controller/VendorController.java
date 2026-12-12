package com.ticketing.controller;

import com.ticketing.model.Role;
import com.ticketing.model.Ticket;
import com.ticketing.security.AuthInterceptor;
import com.ticketing.security.AuthSession;
import com.ticketing.security.RequireRole;
import com.ticketing.service.SimulationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Endpoints for logged-in vendors (producers). */
@RestController
@RequestMapping("/api/vendor")
@RequireRole(Role.VENDOR)
public class VendorController {

    private final SimulationService simulationService;

    public VendorController(SimulationService simulationService) {
        this.simulationService = simulationService;
    }

    /** Release one ticket into the shared pool. */
    @PostMapping("/release")
    public Ticket release(@RequestAttribute(AuthInterceptor.CURRENT_USER) AuthSession user) {
        return simulationService.releaseByUser(user);
    }

    /** How many tickets this vendor released, and which of them have been sold. */
    @GetMapping("/my-tickets")
    public Map<String, Object> myTickets(@RequestAttribute(AuthInterceptor.CURRENT_USER) AuthSession user) {
        List<Ticket> sold = simulationService.getSoldTicketsReleasedBy(user.username());
        return Map.of(
                "released", simulationService.getReleaseCount(user.username()),
                "soldCount", sold.size(),
                "sold", sold);
    }
}
