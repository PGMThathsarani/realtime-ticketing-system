package com.ticketing.repository;

import com.ticketing.model.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    List<Ticket> findTop20ByOrderBySoldAtDesc();

    /** Tickets a customer has bought. */
    List<Ticket> findByCustomerNameOrderBySoldAtDesc(String customerName);

    /** Tickets a vendor released that have been sold. */
    List<Ticket> findByVendorNameOrderBySoldAtDesc(String vendorName);
}
