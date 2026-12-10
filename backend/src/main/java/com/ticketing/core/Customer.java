package com.ticketing.core;

import com.ticketing.model.Ticket;

/**
 * Consumer thread: keeps buying tickets from the pool until the event
 * is sold out or the session is stopped.
 */
public class Customer implements Runnable {

    private final int customerId;
    private final TicketPool pool;
    private final long purchaseIntervalMs;
    private final TicketEventListener listener;

    public Customer(int customerId, TicketPool pool, long purchaseIntervalMs, TicketEventListener listener) {
        this.customerId = customerId;
        this.pool = pool;
        this.purchaseIntervalMs = purchaseIntervalMs;
        this.listener = listener;
    }

    @Override
    public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                Ticket ticket = pool.purchaseTicket(customerId);
                if (ticket == null) {
                    break; // sold out, or session stopped
                }
                listener.onTicketPurchased(customerId, ticket);
                if (purchaseIntervalMs > 0) {
                    Thread.sleep(purchaseIntervalMs);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public int getCustomerId() {
        return customerId;
    }
}
