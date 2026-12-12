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

/** Endpoints for logged-in customers (consumers). */
@RestController
@RequestMapping("/api/customer")
@RequireRole(Role.CUSTOMER)
public class CustomerController {

    private final SimulationService simulationService;

    public CustomerController(SimulationService simulationService) {
        this.simulationService = simulationService;
    }

    /** Buy one ticket from the shared pool. */
    @PostMapping("/purchase")
    public Ticket purchase(@RequestAttribute(AuthInterceptor.CURRENT_USER) AuthSession user) {
        return simulationService.purchaseByUser(user);
    }

    /** Tickets this customer has bought. */
    @GetMapping("/my-tickets")
    public List<Ticket> myTickets(@RequestAttribute(AuthInterceptor.CURRENT_USER) AuthSession user) {
        return simulationService.getTicketsBoughtBy(user.username());
    }
}
