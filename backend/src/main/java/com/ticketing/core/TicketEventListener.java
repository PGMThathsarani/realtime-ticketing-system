package com.ticketing.core;

import com.ticketing.model.Ticket;

/**
 * Callback used by vendor and customer threads to report what they did.
 * Keeps the threading code independent from Spring (easy to unit test).
 */
public interface TicketEventListener {

    void onTicketReleased(String vendorName, Ticket ticket);

    void onTicketPurchased(String customerName, Ticket ticket);

    TicketEventListener NO_OP = new TicketEventListener() {
        @Override public void onTicketReleased(String vendorName, Ticket ticket) { }
        @Override public void onTicketPurchased(String customerName, Ticket ticket) { }
    };
}
