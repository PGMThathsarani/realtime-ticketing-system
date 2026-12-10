package com.ticketing.core;

import com.ticketing.model.Ticket;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The shared buffer in the Producer-Consumer model.
 *
 * Vendors (producers) call {@link #releaseTicket(int)} and customers (consumers) call
 * {@link #purchaseTicket(int)}. All access is guarded by this object's monitor:
 *
 *  - a vendor WAITS while the pool is full (size == maxCapacity)
 *  - a customer WAITS while the pool is empty but more tickets are still coming
 *  - every change calls notifyAll() so waiting threads re-check their condition
 *
 * Because the check and the update happen inside one synchronized block, two customers
 * can never buy the same ticket and the system can never sell more than totalTickets.
 */
public class TicketPool {

    private final Deque<Ticket> tickets = new ArrayDeque<>();
    private final String eventName;
    private final BigDecimal price;
    private final int totalTickets;
    private final int maxCapacity;

    private long nextTicketId = 1;
    private int releasedCount = 0;
    private int soldCount = 0;
    private int peakSize = 0;
    private boolean closed = false;

    public TicketPool(String eventName, BigDecimal price, int totalTickets, int maxCapacity) {
        if (totalTickets <= 0 || maxCapacity <= 0) {
            throw new IllegalArgumentException("totalTickets and maxCapacity must be positive");
        }
        this.eventName = eventName;
        this.price = price;
        this.totalTickets = totalTickets;
        this.maxCapacity = maxCapacity;
    }

    /**
     * Producer side. Blocks while the pool is full.
     *
     * @return the new ticket, or {@code null} if every ticket has already been released
     *         or the pool was closed (the vendor should then stop)
     */
    public synchronized Ticket releaseTicket(int vendorId) throws InterruptedException {
        while (tickets.size() >= maxCapacity && !closed && releasedCount < totalTickets) {
            wait();
        }
        if (closed || releasedCount >= totalTickets) {
            return null;
        }
        Ticket ticket = new Ticket(nextTicketId++, eventName, price, vendorId);
        tickets.addLast(ticket);
        releasedCount++;
        peakSize = Math.max(peakSize, tickets.size());
        notifyAll();
        return ticket;
    }

    /**
     * Consumer side. Blocks while the pool is empty and more tickets may still arrive.
     *
     * @return the purchased ticket, or {@code null} if the event is sold out
     *         or the pool was closed (the customer should then stop)
     */
    public synchronized Ticket purchaseTicket(int customerId) throws InterruptedException {
        while (tickets.isEmpty() && !closed && releasedCount < totalTickets) {
            wait();
        }
        if (closed || tickets.isEmpty()) {
            return null;
        }
        Ticket ticket = tickets.pollFirst();
        ticket.markSold(customerId);
        soldCount++;
        notifyAll();
        return ticket;
    }

    /** Stops the session and wakes every waiting thread so it can exit. */
    public synchronized void close() {
        closed = true;
        notifyAll();
    }

    public synchronized boolean isSoldOut() {
        return soldCount >= totalTickets;
    }

    public synchronized PoolSnapshot snapshot() {
        return new PoolSnapshot(tickets.size(), releasedCount, soldCount, totalTickets, maxCapacity, peakSize);
    }

    /** A consistent, read-only copy of the pool counters taken at one moment. */
    public record PoolSnapshot(int available, int released, int sold,
                               int totalTickets, int maxCapacity, int peakSize) {
        public int remainingToRelease() {
            return totalTickets - released;
        }
    }
}
