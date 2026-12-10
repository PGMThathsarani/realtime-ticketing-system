package com.ticketing.core;

import com.ticketing.model.Ticket;

/**
 * Producer thread: keeps releasing tickets into the pool until all tickets
 * are released or the session is stopped.
 */
public class Vendor implements Runnable {

    private final int vendorId;
    private final TicketPool pool;
    private final long releaseIntervalMs;
    private final TicketEventListener listener;

    public Vendor(int vendorId, TicketPool pool, long releaseIntervalMs, TicketEventListener listener) {
        this.vendorId = vendorId;
        this.pool = pool;
        this.releaseIntervalMs = releaseIntervalMs;
        this.listener = listener;
    }

    @Override
    public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                Ticket ticket = pool.releaseTicket(vendorId);
                if (ticket == null) {
                    break; // all tickets released, or session stopped
                }
                listener.onTicketReleased(vendorId, ticket);
                if (releaseIntervalMs > 0) {
                    Thread.sleep(releaseIntervalMs);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public int getVendorId() {
        return vendorId;
    }
}
